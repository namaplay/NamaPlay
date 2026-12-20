<p align="center">
  <img src="namaplay-cover.png" alt="NamaPlay — نما‌پلی" width="100%"/>
</p>

# 🎬 NamaPlay · نما‌پلی

**English** · [فارسی](README.fa.md)

<p align="center">
  <a href="https://github.com/namaplay1/NamaPlay/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/namaplay1/NamaPlay/total?style=for-the-badge&color=brightgreen"/></a>
  <img alt="Kotlin" src="https://img.shields.io/github/languages/top/namaplay1/NamaPlay?style=for-the-badge&color=blue"/>
  <a href="LICENSE"><img alt="License: MIT" src="https://img.shields.io/github/license/namaplay1/NamaPlay?style=for-the-badge&color=brightgreen"/></a>
  <a href="https://github.com/namaplay1/NamaPlay/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/namaplay1/NamaPlay?style=for-the-badge&color=blue"/></a>
  <a href="https://github.com/namaplay1/NamaPlay/issues"><img alt="Issues" src="https://img.shields.io/github/issues/namaplay1/NamaPlay?style=for-the-badge&color=orange"/></a>
  <a href="https://github.com/namaplay1/NamaPlay/actions/workflows/check-android.yml"><img alt="Build" src="https://img.shields.io/github/actions/workflow/status/namaplay1/NamaPlay/check-android.yml?branch=master&style=for-the-badge&label=build"/></a>
  <img alt="Android 7.0+" src="https://img.shields.io/badge/Android-7.0%2B-brightgreen?style=for-the-badge&logo=android&logoColor=white"/>
  <img alt="UI: Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-purple?style=for-the-badge"/>
</p>

NamaPlay is an Android application for browsing and watching movies, TV
series and live TV channels, with a complete Persian and English
interface. It is designed for phones, tablets and Android TV, and no
account is required to use it.

The Persian interface is a core part of the application rather than a
secondary translation: it includes Persian titles and descriptions,
Jalali dates and Persian digits. The language can be changed at any
time from within the app.

## 🤖 How this project was built

For transparency: **the maintainer does not come from a
software-development background and builds NamaPlay through vibe
coding, working with AI throughout. The entire project was built with
AI.** The direction of the app, the feature requests, the testing on a
real phone and the feedback come from the maintainer; the
implementation — the code, the interface work, the bug fixes and this
documentation — was produced with AI.

Please keep that in mind when reading or reusing the code. The app is
tested on a real device and used daily, but the code may not always
follow the conventions an experienced developer would choose, so
independent review, bug reports and corrections are genuinely welcome.

| | |
|---|---|
| 📱 **Platforms** | Android 7.0+ phones and tablets, and Android TV |
| 🌐 **Languages** | Persian and English |
| 👤 **Account** | Not required |
| 💾 **User data** | Favorites, playlists, history and settings are stored on the device |

## 📸 Screenshots

<p align="center">
  <img src="docs/screenshots/home.jpg" alt="NamaPlay home screen" width="30%"/>
  <img src="docs/screenshots/explore.jpg" alt="NamaPlay explore screen" width="30%"/>
  <img src="docs/screenshots/details.jpg" alt="NamaPlay series details" width="30%"/>
</p>
<p align="center">
  <img src="docs/screenshots/favourites.jpg" alt="NamaPlay favourites screen" width="30%"/>
  <img src="docs/screenshots/settings.jpg" alt="NamaPlay settings screen" width="30%"/>
</p>
<p align="center">
  <img src="docs/screenshots/player.jpg" alt="NamaPlay video player" width="92%"/>
</p>

## ✨ What NamaPlay offers

### 🔍 Discovery and search

Home brings together search, Continue Watching and browsable rows of
content, while Discover contains the full movie, series and live TV
sections. Content can be filtered and sorted by genre, country,
network, actor, director, year and rating, and curated collections
group related titles together.

Each title has a detail page with its poster, rating, country of
origin, cast and crew, similar titles and, for series, the complete
season and episode list. Live TV channels are organized by category
and country, are searchable, and can be saved as favorites.

### ▶️ Playback

Playback is handled by Media3 ExoPlayer, with quality options for both
streaming and downloading. Subtitle size, text and background colors,
outline and position can be adjusted. Links can also be opened in an
external player such as VLC, or passed to a browser or download
manager.

Continue Watching remembers the playback position, including the
episode for series. Followed series are checked for new episodes
locally on the device, with an on-device notification when one
appears; no account or push service is involved.

### ❤️ Library and backup

Favorites support custom playlists, manual reordering and multi-select
operations. Favorites, playlists, Live TV favorites and settings can
be exported as a backup file, optionally protected with a password,
and restored later or on another device. An optional app lock using
biometrics or the device credential is also available.

### 🎨 Personalization

NamaPlay provides light, dark and system themes, selectable accent
colors and a floating glass navigation bar. The information shown on
content cards — country and flag, year, rating and type — can be
configured, each section can use its own grid density, and the font
and font size can be changed in both languages.

## 📺 Android TV

On Android TV, the interface is arranged for remote-control use, with
sidebar navigation, clear D-pad focus movement and layouts that use
the full width of the television screen.

> ⚠️ NamaPlay has not been tested on Android TV yet; so far it has
> only been tested on a phone.

## 📥 Installation

APK files are published on the [Releases page](../../releases/latest).
Each release also includes the full source code as zip and tar.gz
archives.
NamaPlay requires Android 7.0 (API 24) or newer. After downloading the
APK, install it and allow installation from the browser or file
manager if Android requests permission. No registration is required.

> ℹ️ Because NamaPlay is new and distributed outside Google Play,
> Google Play Protect may show a warning during installation. Only
> download NamaPlay from this repository's official Releases page.
> If you trust the download, tap **More details** and then
> **Install anyway**. The full source code is available in this
> repository.

## 🛠️ Technical overview

NamaPlay is a single-activity Kotlin application. The interface is
built with Jetpack Compose and Material 3. Media3 ExoPlayer handles
playback, including HLS and DASH; Coil loads posters and channel
logos; OkHttp handles network requests; WorkManager
runs the on-device new-episode checks; Leanback supports the Android
TV interface; and Haze provides the backdrop blur behind the glass
navigation bar.

The source code is located under
`app/src/main/java/com/namaplay/app/` and is organized into screens,
reusable components, the data layer, navigation, notifications and
utilities.

Building the project requires JDK 17 and Android SDK 36:

```bash
git clone <repository-url>
cd <repository-folder>
./gradlew assembleDebug
./gradlew assembleRelease
```

The release APK is generated at
`app/build/outputs/apk/release/app-universal-release.apk`. In CI, the
version is injected from the release tag
(`-PappVersionName=v1.0.2`), so the installed application reports the
same version as the release it came from.

<details>
<summary>🔐 Release signing and CI secrets</summary>

Signing material is not stored in this repository. For local release
builds, Gradle reads a git-ignored `key.properties` file in the project
root together with the keystore it references:

```properties
storePassword=<keystore password>
keyPassword=<key password>
keyAlias=<key alias>
storeFile=<path to the .jks, relative to the app/ folder>
```

The GitHub Actions workflow (`.github/workflows/build-release.yml`)
recreates those files from repository secrets — `KEY_STORE` (the
keystore, base64-encoded), `KEY_STORE_PASSWORD`, `KEY_PASSWORD` and
`KEY_ALIAS` — only when all four secrets are present. Without them,
the release build falls back to the debug signing key so that a fresh
clone still compiles. A debug-signed APK cannot update a properly
signed installation and must not be published as a release. The
workflow log records which signing path was used.

</details>

## 🙏 Origin and acknowledgements

NamaPlay is based on [**CCloud**](https://github.com/code3-dev/CCloud),
the original project, and credit for that original work belongs to
CCloud. [DarkNama](https://github.com/DarkNamaTv/DarkNamaApp) is also
acknowledged as part of this project's history. Since then, the interface, the
Persian experience, the player, the library features and much of the
application's behavior have been extensively reworked and expanded.

## 📄 License

NamaPlay is distributed under the MIT License. The full license text
and the original copyright notice are preserved in
[LICENSE](LICENSE). NamaPlay does not host or store media content;
all titles, artwork and other materials remain the property of their
respective owners.
