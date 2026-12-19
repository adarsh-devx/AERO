# Aero Music

Aero is a multi-platform music player for listening to music from the internet and from your own library, with a Liquid Glass inspired design. It is a monorepo (one repository with several projects inside it) that builds:

- **Android app** (phone, with tablet/landscape layouts) — Jetpack Compose
- **Windows desktop app** — Compose for Desktop (Kotlin/JVM)
- **Web player** (browser) + **Electron desktop wrapper**
- **Browser extension** (WXT) that connects the web player to your YouTube and Spotify accounts

The name of the package is `com.aero.musicplayer`, and the repository is [adarsh-devx/AERO](https://github.com/adarsh-devx/AERO).

---

## Table of contents

- [Features](#features)
- [Tech stack](#tech-stack)
- [Repository layout](#repository-layout)
- [Requirements](#requirements)
- [Building](#building)
  - [Android](#android)
  - [Desktop (Compose JVM)](#desktop-compose-jvm)
  - [Web and Electron](#web-and-electron)
- [Configuration (keys and secrets)](#configuration-keys-and-secrets)
- [Tests](#tests)
- [CI and releases](#ci-and-releases)
- [Data, accounts and privacy](#data-accounts-and-privacy)
- [Contributing](#contributing)
- [License](#license)

---

## Features

**Listening**
- Streams music from YouTube Music (InnerTube) resolved on-device with NewPipeExtractor, so no API key is needed for search or metadata.
- Plays from other sources too: Spotify, local files, Subsonic servers, downloads, and add-ons.
- Lossless / hi-res audio support through a lossless add-on service, with source preference settings.
- Gapless playback, crossfade, and **Automix** (Aero's own DJ-style mixing: beat and phrase-aware transitions, key and tempo analysis).
- Own bit-perfect audio outputs written in C++: a USB driver and exclusive AAudio, plus DSP (equalizers, AutoEq presets, effects).
- Lyrics (synced), translations, and lyrics-provider support.
- Video playback in the player, picture-in-picture, and quality/decode settings.

**Discovery and library**
- Home feed with recommendations, mixes, and personalized shelves.
- Search with suggestions and history, browse by artist/album/playlist.
- Library: liked songs, playlists, history, and smart recommendations.
- Downloads for offline listening, with smart download rules and upgrade handling.

**Extras**
- Spotify and YouTube account sign-in for your playlists.
- Listen together (shared sessions via QR invite), cast, and TV sign-in codes.
- Discord rich presence, Last.fm and ListenBrainz scrobbling.
- SponsorBlock, comments, and an auto-update check.
- 35 UI languages (`core/src/main/assets/i18n`).
- Widgets and launcher shortcuts on Android.
- The same app on Windows via Compose Desktop, and a web player.

---

## Tech stack

| Area | Tools |
|---|---|
| Android UI | Kotlin, Jetpack Compose (Material 3), Navigation Compose, Coil (images) |
| Design | material-kolor (Material You from artwork), haze (frosted glass), backdrop (Liquid Glass) |
| Core engine | Kotlin, Android Media3, Ktor, kotlinx.serialization, Rhino (YouTube JS) |
| Native audio | C++17, CMake, NDK 27, AAudio, USB Audio |
| Desktop | Kotlin, Compose Multiplatform 1.12 |
| Web | React 19, TypeScript, Vite, Tailwind CSS 4, Zustand, TanStack Query, shaka-player, hls.js, youtubei.js |
| Electron | Electron 45, electron-builder (NSIS installer) |
| Extension | WXT, TypeScript |
| Build | Gradle (Kotlin DSL), AGP 8.10, Kotlin 2.4, pnpm |
| CI | GitHub Actions |

---

## Repository layout

```
AERO/
├── app/                  Android app (:app) — UI, screens, widgets, entry point
├── core/                 Android library (:core) — data sources, playback engine,
│                         downloads, native C++ audio. No UI.
├── shared/               Pure Kotlin/JVM models and helpers (:shared)
├── desktop-compose/      Windows desktop app (:desktop, Compose JVM)
├── web/
│   ├── app/              React web player
│   ├── desktop/          Electron wrapper around the web app
│   ├── extension/        Browser extension (WXT)
│   └── shared/           Shared TypeScript protocols
├── services/lossless-addon/  Lossless add-on service
├── examples/audio-addon/     Sample add-on
├── third_party/          Vendored fonts and native deps
├── scripts/              Release, i18n and utility scripts
├── distribution/fdroid/  F-Droid metadata
├── fastlane/             Store metadata
├── assets/               App icons and site assets
└── .github/workflows/    CI, Android release, Desktop release
```

More detail on modules, dependency rules, and where new code belongs is in [ARCHITECTURE.md](ARCHITECTURE.md).

### How the pieces fit together

- `:app` depends on `:core` and `:shared`.
- `:core` depends on `:shared`.
- `:desktop` does not depend on `:core`/`:app` as Gradle projects. Instead it compiles selected source files from them directly (`sharedFromCore` / `sharedFromApp` in `desktop-compose/build.gradle.kts`), with Android stand-ins ("shims") in `desktop-compose/src/shim/`.
- The web app, extension, and Electron shell all use `web/shared`.

---

## Requirements

- **JDK 17+** (CI uses 21)
- **Android SDK**: platform 37, build-tools 36, NDK `27.2.12479018`, CMake `3.22.1` (for the Android app)
- **Node.js 22+** and **pnpm 12** (for `web/`)
- Windows for the desktop app (the packaging targets MSI/EXE)

---

## Building

### Android

```powershell
# Debug build
.\gradlew.bat :app:assembleDebug

# Release build (signed with the debug key unless signing secrets are set)
.\gradlew.bat :app:assembleRelease
```

APKs are written to `app/build/outputs/apk/`. The release build produces one APK per CPU type (`arm64-v8a`, `armeabi-v7a`, `x86_64`) plus a universal APK. To build only the universal APK:

```powershell
.\gradlew.bat :app:assembleRelease -PuniversalOnly=true
```

Useful flags:
- `-PunsignedRelease=true` builds an unsigned release APK.
- Version comes from `gradle.properties` (`aeroVersionCode`, `aeroVersionName`).

### Desktop (Compose JVM)

```powershell
# Run the desktop app
.\gradlew.bat :desktop:run

# Package installers
.\gradlew.bat :desktop:packageReleaseMsi
```

The desktop entry point is `com.aero.musicplayer.desktop.MainKt` in `desktop-compose/`.

### Web and Electron

From the `web/` folder:

```powershell
cd web
pnpm install

# Web player
pnpm --filter @aero/app dev      # dev server
pnpm --filter @aero/app build    # production build

# Electron desktop wrapper
pnpm --filter @aero/desktop start

# Browser extension
pnpm --filter @aero/extension typecheck
```

`pnpm -r typecheck` and `pnpm -r test` run typechecking/tests in every web package.

---

## Configuration (keys and secrets)

Aero builds without any keys, but some integrations stay off until you supply them. Keys are read from environment variables (`local.properties` also works for `YOUTUBE_API_KEY`):

| Key | Used for |
|---|---|
| `YOUTUBE_API_KEY` | poToken requests to YouTube |
| `LASTFM_API_KEY`, `LASTFM_API_SECRET` | Last.fm scrobbling (32 hex characters) |
| `DISCORD_APP_ID` | Discord rich presence card |
| `AERO_KEYSTORE`, `AERO_KEYSTORE_PASSWORD`, `AERO_KEY_ALIAS`, `AERO_KEY_PASSWORD` | Release signing for the Android APK |

Never commit real keys. `local.properties` and keystores are git-ignored.

---

## Tests

```powershell
# Android/JVM unit tests (core engine, library, downloads, Automix, add-ons)
.\gradlew.bat :core:testDebugUnitTest
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :shared:jvmTest

# Web packages
cd web
pnpm -r test
```

The Android app uses Robolectric for tests that need Android resources, and also renders screens to images to check layouts.

---

## CI and releases

Three GitHub Actions workflows in `.github/workflows/`:

- **`ci.yml`** runs on every push and pull request: builds, unit tests, lint (Android UI, services, website, and web checks), and release APKs.
- **`release.yml`** publishes a GitHub release with signed APKs when a `v*` tag is pushed, or when `main` has a `versionName` that isn't released yet. It needs the signing secrets listed above; without them nothing is published.
- **`desktop-release.yml`** follows a successful Release and attaches the Windows installers to the same release (or runs by hand with a tag).

To make a release: bump `aeroVersionName`/`aeroVersionCode` in `gradle.properties`, merge to `main`, and the release workflow takes it from there.

---

## Data, accounts and privacy

- The app talks to third-party services (YouTube, Spotify, Last.fm, and the others you sign in to or configure) using their APIs. What those services collect is governed by their own policies.
- Add-ons run as separate services you choose to install.
- `keys/` and `local.properties` are for local secrets only and are ignored by git.

---

## Contributing

1. Fork the repository and create a branch.
2. Follow the placement rules in [ARCHITECTURE.md](ARCHITECTURE.md) for new code.
3. Keep builds and tests green: `.\gradlew.bat build` for Gradle, `pnpm -r typecheck` and `pnpm -r test` for web.
4. Open a pull request with a clear description of the change.

---

## License

Aero is licensed under the **MIT License** (see [LICENSE](LICENSE)): you may use, modify, and redistribute the code freely, as long as the copyright notice is kept.

**Music and content are not covered by this license.** Songs, videos, artwork, lyrics, and everything else played or downloaded through Aero belong to their respective owners (YouTube, artists, labels, and other rights holders) and stay under their own terms and copyright. Aero is a player; it does not grant any rights to that content.
