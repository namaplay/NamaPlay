# Contributing to NamaPlay · مشارکت در نما‌پلی

Thank you for your interest in NamaPlay. Contributions, bug reports and
corrections are welcome in English or Persian.
از علاقه‌تان به نما‌پلی سپاسگزاریم. مشارکت، گزارش اشکال و اصلاح‌ها به
زبان انگلیسی یا فارسی خوش‌آمدند.

## A note on how this project is built

For transparency: the maintainer does not come from a
software-development background and builds NamaPlay through vibe
coding, working with AI throughout. The app is tested on a real device
and used daily, but the code may not always follow the conventions an
experienced developer would choose. Independent review and corrections
are therefore genuinely welcome — please be kind and specific.

برای شفافیت: نگهدارندهٔ پروژه پیشینه‌ای در توسعهٔ نرم‌افزار ندارد و
نما‌پلی را به روش وایب‌کدینگ و در تمام مسیر با کمک هوش مصنوعی
می‌سازد. برنامه روی دستگاه واقعی آزمایش می‌شود، اما کد همیشه از
قراردادهای رایج توسعه پیروی نمی‌کند؛ بازبینی و اصلاح شما واقعاً
خوش‌آمد است.

## Reporting bugs / گزارش اشکال

Please use the bug-report issue template and include: NamaPlay version,
Android version, device model, app language (Persian/English), steps to
reproduce, what you expected, what happened, and a screenshot or screen
recording if possible.

لطفاً از قالب گزارش اشکال استفاده کنید و نسخهٔ نما‌پلی، نسخهٔ
اندروید، مدل دستگاه، زبان برنامه، مراحل بازتولید، نتیجهٔ مورد انتظار
و نتیجهٔ واقعی را بنویسید؛ تصویر یا ویدیوی صفحه هم اگر ممکن است
پیوست کنید.

## Suggesting features / پیشنهاد قابلیت

Use the feature-request template. Describe the problem first, then the
idea. Small, focused suggestions are easier to act on.

از قالب پیشنهاد قابلیت استفاده کنید؛ اول مسئله را توضیح دهید، بعد
ایده را.

## Pull requests

- Keep each pull request small and focused on one change.
- For UI changes, include before/after screenshots (and note whether
  they are Persian/RTL or English).
- If you add or change user-visible text, update both the English and
  Persian strings where you can; if you cannot, say so in the PR.
- Do not remove existing features, genres or UI without discussing it
  in an issue first.
- Never commit signing keys, passwords, tokens or other secrets.
  `key.properties` and keystores are git-ignored — keep it that way.
- Building requires JDK 17 and Android SDK 36:

  ```bash
  ./gradlew assembleDebug
  ```

## Origin

NamaPlay is based on ccloud, the original project, and credit for that
original work belongs to ccloud. DarkNama is acknowledged as part of
this project's history.
