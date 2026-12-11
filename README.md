# سونار صوتی — پروژهٔ اندروید

این مخزن یک پوستهٔ Native Android با Java برای اجرای محتوای وب محلی در WebView است. فایل‌های وب را در مسیر `app/src/main/assets/` قرار دهید؛ صفحهٔ آغازین `index.html` است. برای انتخاب فایل صوتی، جاوااسکریپت می‌تواند `AndroidAudio.pickAudioFile()` را فراخوانی کند و پس از انتخاب فایل، تابع `window.loadAudioFromBase64(base64)` با دادهٔ Base64 فراخوانی می‌شود. برای مدیریت توقف و ادامهٔ صفحه نیز توابع اختیاری `window.stopSonarLifecycle()` و `window.resumeSonarLifecycle()` پشتیبانی می‌شوند.

## ساخت APK با GitHub Actions

1. از Git CLI در ریشهٔ پروژه پوشه را به GitHub بفرستید. این روش پوشهٔ مخفی `.github` و گردش‌کار Actions را هم همراه commit می‌فرستد:

   ```bash
   git init
   git add .
   git commit -m "Add Acoustic Sonar Android app"
   git branch -M main
   git remote add origin https://github.com/USERNAME/REPOSITORY.git
   git push -u origin main
   ```

   به‌جای `USERNAME/REPOSITORY` آدرس مخزن خودتان را بگذارید. برای به‌روزرسانی‌های بعدی از `git add .`، `git commit` و `git push` استفاده کنید.

2. هر push به شاخهٔ `main` یا `master`، ساخت APK را اجرا می‌کند. برای اجرای دستی در GitHub به **Actions → Build Android APK → Run workflow** بروید و **Run workflow** را بزنید.
3. پس از پایان موفق، همان اجرای workflow را باز کنید و از بخش **Artifacts** فایل `acoustic-sonar-apk` را دانلود کنید. فایل ZIP دانلودشده حاوی `app-debug.apk` است.
4. APK را به گوشی اندرویدی منتقل و نصب کنید. اگر پیام امنیتی نمایش داده شد، برای برنامه‌ای که فایل را از آن باز می‌کنید گزینهٔ **Allow from this source / اجازه از این منبع** را فعال کنید. APK خروجی debug است و برای انتشار عمومی، نسخهٔ release امضاشده بسازید.

## حریم خصوصی و شبکه

برنامه به مجوز اینترنت نیاز ندارد و هیچ سروری ندارد؛ پس از نصب، کاملاً آفلاین است. تنها مجوز اعلام‌شده در Manifest، دسترسی به میکروفون (`RECORD_AUDIO`) است. فایل‌های انتخاب‌شده با انتخاب‌گر اسناد سیستم باز می‌شوند.
