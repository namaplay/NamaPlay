<div align="center">

<img src="namaplay-cover.png" alt="NamaPlay · نما‌پلی" width="100%">

# NamaPlay · نما‌پلی

**Movies, series and live TV on Android, with a fully Persian and English interface.**
No account. No sign-up. Just open and watch.

[![Latest release](https://img.shields.io/github/v/release/namaplay1/NamaPlay?style=flat-square&color=brightgreen)](https://github.com/namaplay1/NamaPlay/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/namaplay1/NamaPlay/total?style=flat-square&color=brightgreen)](https://github.com/namaplay1/NamaPlay/releases)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#installation)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#tech-stack)
[![Build](https://img.shields.io/github/actions/workflow/status/namaplay1/NamaPlay/check-android.yml?branch=master&style=flat-square&label=build)](https://github.com/namaplay1/NamaPlay/actions/workflows/check-android.yml)
[![License: MIT](https://img.shields.io/github/license/namaplay1/NamaPlay?style=flat-square)](LICENSE)

[**⬇️ Download**](https://github.com/namaplay1/NamaPlay/releases/latest) ·
[Features](#features) ·
[Screenshots](#screenshots) ·
[Build from source](#build-from-source) ·
[Contributing](#contributing)

**English** · [فارسی](README.fa.md)

</div>

---

## Overview

NamaPlay is an Android app for browsing and watching movies, TV series and live TV channels. It runs on phones, tablets and Android TV, and works without any account.

The Persian interface is a first-class part of the app, not an afterthought: it includes Persian titles and descriptions, Jalali dates and Persian digits. You can switch between Persian and English at any time from within the app.

| | |
|---|---|
| 📱 **Platforms** | Android 7.0+ phones and tablets, plus Android TV |
| 🌐 **Languages** | Persian and English |
| 👤 **Account** | Not required |
| 💾 **Your data** | Bookmarks, playlists, history, downloads and settings stay on your device |
| 📄 **License** | MIT |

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

## Screenshots

<p align="center">
  <img src="docs/screenshots/home.jpg" alt="Home" width="32%">
  <img src="docs/screenshots/explore.jpg" alt="Explore" width="32%">
  <img src="docs/screenshots/details.jpg" alt="Series details" width="32%">
</p>
<p align="center"><sub>Home · Explore · Details</sub></p>

<p align="center">
  <img src="docs/screenshots/favourites.jpg" alt="Bookmarks" width="32%">
  <img src="docs/screenshots/settings.jpg" alt="Settings" width="32%">
</p>
<p align="center"><sub>Bookmarks · Settings</sub></p>

<p align="center">
  <img src="docs/screenshots/player.jpg" alt="NamaPlay video player" width="100%">
</p>
<p align="center"><sub>Player</sub></p>

## Features

### 🔍 Discovery and search

- **Home** with search, *Continue Watching* and browsable content rows
- **Discover** sections for movies, series and live TV
- Filter and sort by genre, country, network, actor, director, year and rating
- Curated collections that group related titles
- Rich **detail pages**: poster, rating, country, cast and crew, similar titles and the full season and episode list for series
- **Live TV** organized by Persian channels, category and country, searchable, with channel bookmarks

### ▶️ Playback

- Powered by **Media3 ExoPlayer** (HLS and DASH supported)
- Redesigned player panel with **Quality, Audio, Subtitle and Playback** tabs, an episode list for series, previous/next episode, sleep timer, picture-in-picture, playback speed and quick-seek controls
- Customizable subtitles: size, text and background color, outline, position, delay, encoding and uploaded subtitle files
- Open links in an **external player** (such as VLC, MX Player or KMPlayer when installed), a browser or a download manager
- **Continue Watching** remembers your position, including the episode for series; **Last Watched** can be filtered to all titles, movies or series, with watched percentage and finished state
- **New-episode alerts** for followed series, checked locally on your device. No account or push service involved
- Live TV playback shows the channel name and hides controls that do not apply to a live stream

### 🔖 Bookmarks, downloads and backup

- **Bookmarks** with **custom playlists**, manual reordering, search, sorting and multi-select
- **In-app downloads** for movies and episodes: background progress with notifications, pause, resume, retry, segmented connections, Wi-Fi-only option, offline details and playback, and files saved under `Download/NamaPlay`
- **Backup and restore** of bookmarks, playlists, Live TV bookmarks and settings, with optional password protection; automatic backups are kept on the device
- Optional **app lock** using biometrics or your device credential

### 🎨 Personalization

- Light, dark and system themes with selectable accent colors
- Floating glass navigation bar
- Configurable card info: country and flag, year, rating and type
- Separate grid density for each section
- Font and font size options in both languages

### 📺 Android TV

The TV interface is built for remote-control use: sidebar navigation, clear D-pad focus movement and layouts that use the full width of the screen.

> [!WARNING]
> NamaPlay has **not been tested on Android TV yet**. So far it has only been tested on a phone.

## Installation

1. Open the [**Releases page**](https://github.com/namaplay1/NamaPlay/releases/latest) and download the latest APK.
2. Open the file. If Android asks, allow installation from your browser or file manager.
3. Install and launch. No registration needed.

**Requirements:** Android 7.0 (API 24) or newer.

> [!NOTE]
> NamaPlay is new and distributed outside Google Play, so Google Play Protect may show a warning. Only download it from this repository's official Releases page. If you trust the download, tap **More details → Install anyway**. The full source code is available here for review, and every release also includes source archives (zip and tar.gz).

## Tech stack

| Area | Technology |
|---|---|
| Language | Kotlin (single-activity app) |
| UI | Jetpack Compose + Material 3 |
| Playback | Media3 ExoPlayer (HLS, DASH) |
| Images | Coil |
| Networking | OkHttp |
| Background work | WorkManager (on-device new-episode checks) |
| Android TV | Leanback |
| Blur effects | Haze (glass navigation bar) |

The source lives under `app/src/main/java/com/namaplay/app/` and is organized into screens, reusable components, the data layer, navigation, notifications and utilities.

## Build from source

**Prerequisites:** JDK 17 and Android SDK 36.

```bash
git clone https://github.com/namaplay1/NamaPlay.git
cd NamaPlay

# Debug build
./gradlew assembleDebug

# Release build
./gradlew assembleRelease
```

The release APK is generated at:

```
app/build/outputs/apk/release/app-universal-release.apk
```

In CI, the app version is injected from the release tag (for example `-PappVersionName=v1.0.2`), so the installed app reports the same version as the release it came from.

<details>
<summary><b>🔐 Release signing and CI secrets</b></summary>

<br>

Signing material is never stored in this repository. For local release builds, Gradle reads a git-ignored `key.properties` file in the project root, together with the keystore it references:

```properties
storePassword=<keystore password>
keyPassword=<key password>
keyAlias=<key alias>
storeFile=<path to the .jks, relative to the app/ folder>
```

The GitHub Actions workflow (`.github/workflows/build-release.yml`) recreates these files from repository secrets, but only when all four are present:

| Secret | Purpose |
|---|---|
| `KEY_STORE` | The keystore file, base64-encoded |
| `KEY_STORE_PASSWORD` | Keystore password |
| `KEY_PASSWORD` | Key password |
| `KEY_ALIAS` | Key alias |

Without these secrets, the release workflow **fails instead of publishing** an APK signed with the wrong key, so a published release can always update the previous one.

</details>

## Contributing

Bug reports, ideas and pull requests are welcome.

- 🐞 Found a bug or have a suggestion? [Open an issue](https://github.com/namaplay1/NamaPlay/issues).
- 🔧 Want to contribute code? Read [CONTRIBUTING.md](CONTRIBUTING.md) first.
- 🔒 Found a security problem? Please follow [SECURITY.md](SECURITY.md) instead of opening a public issue.

## Origin and acknowledgements

NamaPlay is based on [**CCloud**](https://github.com/code3-dev/CCloud), and credit for that original work belongs to its author. [DarkNama](https://github.com/DarkNamaTv/DarkNamaApp) is also acknowledged as part of this project's history. Since then, the interface, the Persian experience, the player, the library features and much of the app's behavior have been extensively reworked and expanded.

## License and disclaimer

NamaPlay is released under the [MIT License](LICENSE). The full license text and the original copyright notice are preserved in that file.

NamaPlay does not host or store any media content. All titles, artwork and other materials remain the property of their respective owners.

---

<div align="center">

If NamaPlay is useful to you, a ⭐ on the repository helps others find it.

</div>
