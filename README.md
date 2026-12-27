# مدیریت املاک (Android)

پروژه اندروید فارسی و راست‌چین، با ذخیره‌سازی محلی SQLite و پشتیبان‌گیری.

## ساخت APK با GitHub Actions
1. محتوای این ZIP را مستقیماً در ریشه یک مخزن GitHub قرار دهید؛ پوشه `.github` باید کنار `settings.gradle` و `build.gradle` باشد.
2. در GitHub به تب **Actions** بروید.
3. گردش‌کار **Build Android APK** را انتخاب کرده و **Run workflow** را بزنید.
4. پس از سبز شدن اجرا، وارد همان اجرای workflow شوید و از بخش **Artifacts** فایل `amlak-manager-debug-apk` را دریافت کنید.
5. فایل ZIP مربوط به Artifact را باز کنید؛ فایل `app-debug.apk` داخل آن است.

با هر push به شاخه `main` یا `master` نیز ساخت به‌صورت خودکار اجرا می‌شود.

## ساختار
- `settings.gradle` و `build.gradle`: تنظیمات Gradle
- `app/`: کد اپلیکیشن
- `.github/workflows/build-apk.yml`: ساخت خودکار APK

حداقل نسخه اندروید: Android 8.0 (API 26).
