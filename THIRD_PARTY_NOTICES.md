# Third-Party Notices

NamaPlay's own source code is licensed under the MIT License; see
[`LICENSE`](LICENSE), which preserves the original copyright notice
(Copyright (c) 2025 Hossein Dark). NamaPlay is based on
[CCloud](https://github.com/code3-dev/CCloud); DarkNama is acknowledged
as part of this project's history (see `README.md`, "Origin and
acknowledgements").

This file lists the third-party software, fonts and other materials
that are bundled with, or used to build and test, NamaPlay, together
with their licenses. Full license texts are kept in
[`licenses/`](licenses/). Nothing in this file grants rights in any
third-party name, logo or artwork; see "Names, logos and artwork"
below.

Versions below are the versions declared in
`gradle/libs.versions.toml` and `app/build.gradle.kts` at the time of
writing. When a dependency or font is added, removed or upgraded,
update this file in the same change.

## Runtime libraries

All of the following are licensed under the **Apache License, Version
2.0** ([`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt)), unless
noted otherwise.

### AndroidX, Jetpack Compose and Media3 (Google / The Android Open Source Project)

| Component | Declared version |
| --- | --- |
| `androidx.core:core-ktx` | 1.16.0 |
| `androidx.lifecycle:lifecycle-runtime-ktx`, `lifecycle-viewmodel-compose`, `lifecycle-process` | 2.8.7 |
| `androidx.activity:activity-compose` | 1.10.1 |
| Jetpack Compose BOM `androidx.compose:compose-bom` (governs `ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, `material-icons-core`, `material-icons-extended`) | 2024.09.00 |
| `androidx.navigation:navigation-compose` | 2.8.7 |
| `androidx.media3:media3-exoplayer`, `media3-ui`, `media3-exoplayer-dash`, `media3-exoplayer-hls` | 1.4.1 |
| `androidx.biometric:biometric` | 1.2.0-alpha05 |
| `androidx.leanback:leanback`, `leanback-preference` | 1.0.0 |
| `androidx.work:work-runtime-ktx` | 2.10.0 |

Copyright © The Android Open Source Project and contributors.
Material Icons (`material-icons-core` / `material-icons-extended`) are
part of this group and are likewise Apache-2.0 licensed. The two
notification vector drawables in `app/src/main/res/drawable/`
(`ic_stat_download.xml`, `ic_stat_new_episode.xml`) use Material icon
path data under the same license. The stock adaptive-icon foreground
in `ic_launcher_foreground.xml` is the Android Open Source Project
template artwork (Apache-2.0); the launcher icon actually used by the
app is `@mipmap/ic_launcher` (see "Names, logos and artwork").

Transitive AndroidX/Google components pulled in by the above (for
example annotation, collection, fragment, savedstate, emoji2,
profileinstaller, startup, tracing, Guava `listenablefuture`, and the
Media3 container/datasource/decoder/extractor modules) are likewise
Apache-2.0 licensed by their respective copyright holders. The exact
transitive set is resolved by Gradle at build time; each artifact's
own POM and bundled notices remain authoritative for that artifact.

### Other runtime libraries

| Component | Version | Copyright holder | License |
| --- | --- | --- | --- |
| Accompanist System UI Controller (`com.google.accompanist:accompanist-systemuicontroller`, incl. `accompanist-drawablepainter`) | 0.36.0 | Google / Accompanist contributors | Apache-2.0 |
| Haze (`dev.chrisbanes.haze:haze-android`) | 1.1.1 | Copyright 2024 Chris Banes | Apache-2.0 |
| Coil (`io.coil-kt:coil-compose`, `coil-svg`, incl. `coil`, `coil-base`, `coil-compose-base`) | 2.7.0 | Coil Contributors | Apache-2.0 |
| AndroidSVG (`com.caverock:androidsvg-aar`, transitive via `coil-svg`) | 1.4 | Paul LeBeau / AndroidSVG contributors | Apache-2.0 |
| OkHttp (`com.squareup.okhttp3:okhttp`) | 4.12.0 | Square, Inc. | Apache-2.0 |
| Okio (`com.squareup.okio:okio`, transitive via OkHttp/Coil) | resolved by Gradle | Square, Inc. | Apache-2.0 |
| Kotlin standard library (`org.jetbrains.kotlin:kotlin-stdlib`) | 2.0.21 (Kotlin version) | JetBrains s.r.o. and Kotlin contributors | Apache-2.0 |
| Kotlinx Coroutines (`org.jetbrains.kotlinx:kotlinx-coroutines-android`) | 1.7.3 | JetBrains s.r.o. and contributors | Apache-2.0 |
| Kotlinx Serialization JSON (`org.jetbrains.kotlinx:kotlinx-serialization-json`) | 1.6.0 | JetBrains s.r.o. and contributors | Apache-2.0 |

## Build-time and test-only components

These are not shipped in the release APK, but are used to build or
test NamaPlay and are listed for completeness.

| Component | Version | License |
| --- | --- | --- |
| Gradle (wrapper distribution) | 8.11.1 | Apache-2.0 (Gradle, Inc. and contributors) |
| Android Gradle Plugin (`com.android.application`) | 8.9.2 | Apache-2.0 (Google / The Android Open Source Project) |
| Kotlin Gradle / Compose / Serialization plugins (`org.jetbrains.kotlin.*`) | 2.0.21 | Apache-2.0 (JetBrains s.r.o. and contributors) |
| JUnit 4 (`junit:junit`) | 4.13.2 | Eclipse Public License 1.0 ([`licenses/EPL-1.0.txt`](licenses/EPL-1.0.txt)); Hamcrest (`org.hamcrest:hamcrest-core`, transitive) is BSD-3-Clause-style licensed by its contributors |
| AndroidX Test (`androidx.test.ext:junit` 1.2.1, `androidx.test.espresso:espresso-core` 3.6.1, Compose `ui-test-junit4`, `ui-tooling`, `ui-test-manifest`) | as declared / via Compose BOM | Apache-2.0 |
| Kotlinx Coroutines Test (`org.jetbrains.kotlinx:kotlinx-coroutines-test`) | 1.7.3 | Apache-2.0 |
| OkHttp MockWebServer (`com.squareup.okhttp3:mockwebserver`) | 4.12.0 | Apache-2.0 (Square, Inc.) |
| JSON in Java (`org.json:json`) | 20240303 | The JSON License ([`licenses/JSON.txt`](licenses/JSON.txt)), Copyright (c) 2002 JSON.org |

## Fonts

The font files in `app/src/main/res/font/` are licensed under the
**SIL Open Font License, Version 1.1**
([`licenses/OFL-1.1.txt`](licenses/OFL-1.1.txt)). The fonts may be
bundled and redistributed with this software provided the copyright
notices below and the OFL text are kept with them; they may not be
sold by themselves, and modified versions must remain under the OFL
and must not use a Reserved Font Name without permission.

| Family | Files / weights bundled | Copyright / authors |
| --- | --- | --- |
| Vazirmatn | Regular, Medium, SemiBold, Bold | Saber Rastikerdar and the Vazirmatn project authors |
| Sahel | Regular, SemiBold, Bold | Copyright 2015–2022 Saber Rastikerdar. Upstream Sahel releases note that any non-Arabic glyphs/data borrowed from Open Sans remain under the Apache License 2.0; that notice is retained here. |
| Samim | Regular, Medium, Bold | Saber Rastikerdar; upstream embedded notices retained |
| Shabnam | Regular, Medium, Bold | Copyright (c) 2015 Saber Rastikerdar, with Reserved Font Name "Shabnam" |
| Gandom | Regular | Saber Rastikerdar; upstream embedded notices retained |
| Inter | Regular, Medium, SemiBold, Bold | The Inter Project Authors (Rasmus Andersson and contributors) |
| Poppins | Regular, Medium, SemiBold, Bold | The Poppins Project Authors (Indian Type Foundry, Jonny Pinhorn and contributors) |
| Montserrat | Regular, Medium, SemiBold, Bold | The Montserrat.Git Project Authors (Julieta Ulanovsky and collaborators) |
| Nunito | Regular, Medium, SemiBold, Bold | The Nunito Project Authors (Vernon Adams and collaborators) |
| Lato | Regular, Bold | Łukasz Dziedzic (tyPoland) and contributors |

Exact upstream version numbers of the bundled `.ttf` files were not
recorded in this repository when the files were added; the family
attributions above follow `docs/optional-fonts.md` and the upstream
projects. If a font file is ever replaced, record its upstream
version and keep its original copyright notice with it.

## Names, logos and artwork

The following materials are **not** licensed under the MIT License or
any license in `licenses/`, and no rights in them are granted by this
repository:

- **Network/streaming-service logos** in
  `app/src/main/res/drawable-nodpi/network_*.png` (for example
  Netflix, Disney+, HBO/Max, Amazon Prime Video, Apple TV+, BBC, and
  the other services named by the file names). These names and logos
  are trademarks and/or copyrighted artwork of their respective
  owners. They are included only to identify the corresponding
  network/service inside the app (nominative use); NamaPlay is not
  affiliated with, sponsored by, or endorsed by any of them. The
  original source and license of each individual logo file were not
  recorded in this repository, so their provenance could not be
  verified from local metadata.
- **Iran Lion and Sun flag** (`drawable-nodpi/flag_iran_lion_sun.png`).
  The source file and its license were not recorded in this
  repository and could not be verified from local metadata. Other
  country flags shown in the app are rendered at runtime (emoji/text)
  rather than bundled as image files, apart from this one.
- **Background images** `app/src/main/res/drawable/s1.jpg`–`s4.jpg`.
  Their original source, author and license were not recorded in this
  repository and could not be verified from local metadata.
- **NamaPlay branding**: the app logo/launcher icons
  (`mipmap-*/ic_launcher.webp`), `drawable/splash_logo.png`,
  `drawable-xhdpi/tv_banner.png` and `namaplay-cover.png`. The real
  NamaPlay logo was supplied by the maintainer; these files are part
  of the project identity and are not offered under a separate
  third-party license.
- **Screenshots** in `docs/screenshots/` are screenshots of NamaPlay
  itself. Movie/series posters, stills and other artwork visible in
  them (and artwork, channel logos and other content the app displays
  at runtime, including Live TV channel logos loaded remotely) remain
  the property of their respective owners. NamaPlay does not host or
  store media content; see `README.md`, "License and disclaimer".

## Cast & Crew photos (loaded at runtime)

The «دست‌اندرکاران» / Cast & Crew section on the movie and series
details screens loads a photo for each credited person at runtime;
no person photo is bundled with the app. Sources, in order:

- **Wikipedia / Wikimedia** (English and Persian editions) — the
  page image of the person's own article, fetched through the
  MediaWiki API (`prop=pageimages`, standard 330px thumbnail;
  the original file only in the fullscreen viewer) and served
  from `thumb.wikimedia.org` / `upload.wikimedia.org`. For a
  Persian name the Persian article's English langlink
  (`prop=langlinks`) may lead to the same person's English
  article image. Article text is CC BY-SA; each image keeps
  its own license and author as recorded on its Wikimedia
  Commons / Wikipedia file page.
- **TVMaze** — people search (`api.tvmaze.com/search/people`, images
  from `static.tvmaze.com`), used only when Wikipedia has no photo
  for an exact name match (for a Persian name, under the English
  langlink title above). TVMaze data is CC BY-SA; images remain
  the property of their respective owners.
- **Wikidata** — entity search and claims (`www.wikidata.org`);
  the image (P18) of a human entity, served as a bounded
  Wikimedia thumbnail. Wikidata data is CC0; the image keeps
  its own license and author as recorded on its file page.
- **Wikimedia Commons** — exact-name file search
  (`commons.wikimedia.org`), bounded thumbnail from
  `thumb.wikimedia.org`; each image keeps its own license and
  author as recorded on its file page.
- **Open Library** — author search (`openlibrary.org`), bounded
  author photo from `covers.openlibrary.org`; images remain the
  property of their respective owners.

Photos are shown only on an exact name match and are cached on the
device; they are not redistributed by this project.

## License texts

- [`licenses/Apache-2.0.txt`](licenses/Apache-2.0.txt) — Apache
  License, Version 2.0 (runtime/build libraries above).
- [`licenses/OFL-1.1.txt`](licenses/OFL-1.1.txt) — SIL Open Font
  License, Version 1.1 (all bundled fonts above).
- [`licenses/EPL-1.0.txt`](licenses/EPL-1.0.txt) — Eclipse Public
  License, Version 1.0 (JUnit 4, test-only).
- [`licenses/JSON.txt`](licenses/JSON.txt) — The JSON License
  (`org.json:json`, test-only).
- [`LICENSE`](LICENSE) — MIT License (NamaPlay's own code).
