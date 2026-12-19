# Aero Architecture Guide

This document describes the current repository layout, module boundaries, cross-platform coupling rules, and where new code belongs. Keep this file aligned as the repository evolves through future structural cleanups.

---

## 1. Repository Map

Aero is a multi-platform monorepo combining a Gradle/Kotlin workspace (Android, JVM Desktop, shared core) and a pnpm/TypeScript workspace (Web app, Electron shell, browser extension, shared protocol).

| Path | Stack | Responsibility |
|---|---|---|
| `app/` | Android, Jetpack Compose (`:app`) | Phone UI, navigation, widgets, Android app entry point. Depends on `:core` and `:shared`. |
| `core/` | Android Library, Kotlin, C++ JNI (`:core`) | Shared Android/JVM engine: data sources (InnerTube, Spotify, lossless, lyrics, reco), history/library, downloads, Media3 playback service, DSP/native audio, i18n assets. No UI. |
| `shared/` | Kotlin/JVM (`:shared`) | Pure shared models and helpers (`Models.kt`, `ArtistCredits.kt`, `AlbumMatch.kt`, `Lyrics.kt`, `SongParts.kt`). Zero Android dependencies. |
| `desktop-compose/` | Kotlin, Compose Desktop (`:desktop`) | **Compose JVM Desktop app** (Windows; renamed from `desktop/` to avoid colliding with `web/desktop/`). Compiles selected source files from `:core` and `:app` directly using Android stand-ins in `desktop-compose/src/shim/`. |
| `web/app/` | React, TypeScript | Browser music player UI, client playback, lyrics, recommendations, state. |
| `web/desktop/` | Electron, TypeScript | **Electron wrapper** around `web/app` (distinct from root `desktop/`). |
| `web/extension/` | WXT, TypeScript | Browser extension (popup, grant flow, relay content script, YouTube/Spotify helpers). |
| `web/shared/` | TypeScript | Shared wire protocols and bridge utilities (`addons`, `bridge`, `share`). |
| `services/lossless-addon/` | Service | Lossless audio add-on service, VPS configs, and reports. |
| `examples/audio-addon/` | Examples | Sample audio add-on integration. |
| `third_party/` | Native/Assets | Vendored fonts and native dependencies (`ffmpeg-dolby`, `miniaudio`, etc.). |
| `scripts/` | Python/Shell | Release, i18n, and repo utility scripts. |
| `.github/workflows/` | GitHub Actions | CI, Android release, and Desktop release pipelines. |

---

## 2. Module & Dependency Flow

```mermaid
flowchart TD
    app[":app (Android Compose UI)"]
    core[":core (Android Library + C++ JNI)"]
    shared[":shared (Pure Kotlin/JVM Models)"]
    desktop[":desktop (desktop-compose/ Compose JVM)"]
    shim["desktop-compose/src/shim (Android stand-ins)"]

    app --> core
    app --> shared
    core --> shared
    desktop -. "cherry-picks files via sharedFromCore" .-> core
    desktop -. "cherry-picks files via sharedFromApp" .-> app
    desktop --> shim

    webApp["web/app (React Web App)"]
    webDesktop["web/desktop (Electron Shell)"]
    webExt["web/extension (WXT Extension)"]
    webShared["web/shared (TS Protocols/Bridge)"]

    webApp --> webShared
    webDesktop --> webShared
    webExt --> webShared
    webDesktop -. "hosts built UI" .-> webApp
```

---

## 3. Critical Coupling Rules (Read Before Moving Files)

1. **`:desktop` cherry-picks exact file paths** in `desktop/build.gradle.kts`:
   - `sharedFromCore` pulls specific `.kt`/`.java` files directly from `core/src/main/java/`.
   - `sharedFromApp` pulls specific UI `.kt` files directly from `app/src/main/java/`.
   - If you move or rename any listed file, **update `desktop/build.gradle.kts` in the same change** or `:desktop` will fail to compile.
2. **Patched upstream classes in `core/`**:
   - `core/src/main/java/org/schabi/newpipe/extractor/utils/Utils.java` overrides the jar class (stripped by `stripNewPipeExtractorUtils` in `core/build.gradle.kts`). Do not move its package path.
   - `core/src/main/java/androidx/media3/decoder/ffmpeg/` holds Media3 decoder integration. Keep its package path intact.
3. **Android shims in `desktop/src/shim/`**:
   - Exists only because files in `sharedFromCore` / `sharedFromApp` reference Android types (`Context`, `SharedPreferences`, `Log`, etc.).
   - Avoid adding new Android dependencies to pure data/logic files in `core/`.
4. **Test resources**:
   - `app/build.gradle.kts` includes `core/src/test/resources` as unit test resources. Do not delete or reorganize those fixtures without updating references.

---

## 4. Naming Clarifications

To avoid confusion while navigating the repository:

- **`desktop-compose/` (root)** = **Compose for Desktop (Kotlin/JVM)** app (Gradle project `:desktop`).
- **`web/desktop/`** = **Electron** desktop wrapper for the web player.
- **`web/app/src/adapters/electron/`** = Web app's **adapter/bridge code** for running inside Electron (not a standalone app; moved from `web/app/src/desktop/`).
- **`web/app/src/adapters/extension/`** = Web app's **adapter/bridge code** for communicating with `web/extension/` (not the extension itself; moved from `web/app/src/extension/`).

---

## 5. Placement Rules for New Code

Keep new code out of already-crowded root folders. Place new files in the narrowest matching subfolder:

- **Android UI (`app/src/main/java/com/aero/musicplayer/ui/`)**
  - Feature screens, sheets, dialogs, and state → `ui/<feature>/` (e.g., `player/`, `library/`, `settings/`, `home/`, `browse/`, `search/`, `share/`, `spotify/`, `wrapped/`).
  - Only truly feature-agnostic reusable primitives → `ui/components/`.
- **Core Engine (`core/src/main/java/com/aero/musicplayer/`)**
  - Domain data sources/features → `data/<domain>/` (e.g., `lyrics/`, `innertube/`, `spotify/`, `lossless/`, `download/`, `history/`, `library/`, `reco/`).
  - Do not drop unrelated files directly into `data/` root or `playback/` root — group by sub-responsibility (`dsp/`, `mix/`, `nativeout/`, or a new cohesive subpackage).
- **Pure Shared Kotlin (`shared/src/jvmMain/kotlin/com/aero/musicplayer/`)**
  - Put new pure Kotlin models, value types, and zero-Android helpers here so both Android and Desktop can depend on them cleanly without shims.
- **Desktop (`desktop/src/main/kotlin/com/aero/musicplayer/desktop/`)**
  - Group new code by area (e.g., `reco/`, and in future cleanups: `audio/`, `player/`, `library/`, `account/`, `shell/`, `design/`, `updater/`) instead of expanding the flat root package.
- **Web App (`web/app/src/`)**
  - Domain modules → `features/` (`features/addons/`, `features/lyrics/`, `features/reco/`, `features/playback/`).
  - Route-level screens only → `pages/`.
  - App chrome/layout only → `shell/`.
  - Pure reusable UI → `components/`.
  - Platform/bridge code → `adapters/electron/` or `adapters/extension/`.
  - Pure stateless utilities → `lib/`.
- **Tests**
  - Mirror the exact package/folder structure of the code under test (`app/src/test`, `core/src/test`, `shared/src/jvmTest`, `desktop/src/test`, or co-located `*.test.ts(x)` in `web/`).

---

## 6. Planned Structural Evolution (Do Not Big-Bang)

Future cleanups should happen in small, move-only steps with green builds/tests after each step:

1. **Phase 1 (Complete):** Architecture map, coupling documentation, and placement rules (zero code changes).
2. **Phase 2 (Complete for flat mega-folders & web adapters):**
   - Organized `desktop/` (62 files), `core/playback/` (46 files), `core/data/` (31 files), `app/ui/player/` (25 files), and `app/ui/components/` (16 files) into cohesive subfolders with package names preserved to keep reflection, manifests, and bytecode unchanged; updated `desktop/build.gradle.kts` (`sharedFromCore` / `sharedFromApp`).
   - Moved `web/app/src/desktop/` → `web/app/src/adapters/electron/`, `web/app/src/extension/` → `web/app/src/adapters/extension/`, and grouped domain modules (`addons/`, `lyrics/`, `reco/`, `playback/`) under `web/app/src/features/`. Updated all `@/` imports and relative paths; verified with `tsc` (0 errors) and `vitest` (46/46 files, 282/282 tests passing).
3. **Phase 3 (In progress — Slices 1–3 complete):** Extracted 5 pure zero-Android Kotlin/JVM files from `:core` into `:shared` (`SecretSealer.kt`, `SupportedLocales.kt`, `ListeningHistoryTarget.kt`, `AppLog.kt`, `SongNames.kt`) and removed them from `sharedFromCore` in `desktop/build.gradle.kts`. Remaining extractions (`:core:network`, `:core:storage`, `:core:playback`) should stay isolated per PR because `:core` owns C++ JNI/CMake, NewPipe stripping, `BuildConfig`, and ProGuard rules.
4. **Phase 4 (In progress — 2 Android shims removed):** Replaced `android.util.Base64` with `java.util.Base64` (`RemoteConfig.kt`) and `android.os.SystemClock` with `System.nanoTime() / 1_000_000L` (`RemoteConfig.kt`, `LyricsRepository.kt`, `Tips.kt`), and deleted `desktop/src/shim/java/android/util/Base64.java` and `desktop/src/shim/java/android/os/SystemClock.java`. Continue migrating pure Kotlin logic out of `sharedFromCore` into `:shared` whenever files are touched to shrink `desktop/src/shim/`.
