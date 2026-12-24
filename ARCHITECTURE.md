# Architecture — Console Front-End

**Package / Application ID:** `com.kvn92.androidfrontend`  
**Stack:** Native Android, Kotlin, Jetpack Compose, Material 3 (skeleton), Room, Preferences DataStore, Coroutines / `StateFlow` / `SharedFlow`  
**Targets:** AYN Thor (real dual-screen), Samsung phones in landscape, and portrait-mode simulated dual-screen testing on any Android phone (`minSdk 29`, `compileSdk 35`, `targetSdk 35`).

---

## 1. Strict MVVM & Rigid Module Boundaries

This project uses a **single `:app` Gradle module** with strict package boundaries enforced under `com.kvn92.androidfrontend` and lightweight manual dependency injection (`core/di/AppContainer.kt`).

```text
app/src/main/java/com/kvn92/androidfrontend/
├── ConsoleLauncherApp.kt         # Initializes AppContainer singleton
├── MainActivity.kt               # Primary display host, HOME launcher, hardware input forwarding
├── CompanionActivity.kt          # Secondary display Activity (own taskAffinity, singleTask)
│
├── data/                         # Plain models, local persistence, remote interface contracts
│   ├── model/                    # Immutable data classes & enums (zero Android/framework imports)
│   ├── local/                    # Room database, entities, DAOs, Preferences DataStore
│   └── remote/                   # Pure interface stubs for Pass 2 (ZERO fake/hardcoded logic)
│
├── core/                         # Android platform engines & DI (no Compose screens)
│   ├── display/                  # DisplayManager dual-screen engine, Presentation fallback, mode resolver
│   ├── input/                    # Controller router (D-pad, sticks, A/B, LB/RB, Start, Home) & haptics
│   ├── system/                   # PackageManager, battery, Wi-Fi/BT, clock, brightness/volume, settings intents
│   └── di/                       # AppContainer & toggleable Pass 1 UI layout-preview catalog
│
├── viewmodel/                    # State holders: one ViewModel per hub + LauncherSessionCoordinator
│
└── ui/                           # Dumb Jetpack Compose views ONLY
    ├── theme/                    # Color palette, typography, launcher theme
    ├── components/               # Reusable FocusFrame, ConsoleFolderCard, GameBoxArtCard, QuickPanel, VirtualController
    └── screens/                  # Hub screens, shared CompanionScreen, Primary/Root scaffolds
```

### Hard Dependency Rules
1. **`ui/` is strictly passive (dumb views):**
   - Compose screens and components render immutable `StateFlow` snapshots and invoke callbacks/lambdas only.
   - `ui/` **must never** import `androidx.room`, `androidx.datastore`, `android.content.pm`, `android.hardware.display`, `java.io.File`, or `data.local`.
2. **`viewmodel/` owns UI state and decoupled navigation:**
   - Exposes immutable `StateFlow<UiState>` for rendering and one-shot `SharedFlow<UiEffect>` for side effects (e.g., launching Android system intents, opening SAF pickers, transient messages).
   - Never holds references to `Activity`, `View`, or `Context`.
3. **`core/` isolates Android OS APIs:**
   - All `DisplayManager`, `Presentation`, `ActivityOptions.setLaunchDisplayId`, `PackageManager`, `AudioManager`, `Settings.System`, `RoleManager`, `Vibrator`, `KeyEvent`, and `MotionEvent` logic lives inside `core/` (with minimal lifecycle forwarding in `MainActivity` / `CompanionActivity`).
   - Hardware controller inputs and virtual simulator controller inputs flow through the exact same `ControllerInputRouter` stream (`RoutedInputEvent`).
4. **`data/remote/` stays pure contracts in Pass 1:**
   - Remote client interfaces (`RommClient`, `RetroAchievementsClient`, `ArtworkScraper`, `ConsoleCatalog`, `AppUpdater`) declare clean contracts with no hardcoded fake network implementations.
   - Toggleable Pass 1 layout-preview placeholder items live separately in `core/di/Pass1PreviewCatalog.kt` so they can be turned off in Settings and cleanly replaced in Pass 2.
5. **Immutable state & Home-safe navigation:**
   - `MainActivity` uses `launchMode="singleTask"`, `CATEGORY_HOME` + `CATEGORY_DEFAULT`, and intercepts `Back` / `B` without ever calling `finish()`.
   - `Back` unwind order: close Quick Panel → close open Console subfolder → return from non-Home hub to `HOME` → consume cleanly at `HOME` root.
   - Physical `KEYCODE_BUTTON_A` / `DPAD_CENTER` / `ENTER` always maps to `CONFIRM`; `KEYCODE_BUTTON_B` / `BACK` / `ESCAPE` always maps to `BACK`; `LB` / `RB` switch hubs; `Start` toggles the Quick Android Panel.

---

## 2. Pass Roadmap

### Pass 1 — Core Foundation & Dual-Screen Engine (Build Now)
- **Home launcher role:** `AndroidManifest.xml` configured with `CATEGORY_HOME`, `CATEGORY_DEFAULT`, `launchMode="singleTask"`, `QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, and `WRITE_SETTINGS`.
- **Real dual-screen + single-screen engine (`core/display/`):**
  - Supports `AUTO` (default), `SINGLE_LANDSCAPE`, `REAL_DUAL_DISPLAY`, and `SIMULATED_DUAL_PORTRAIT`, plus a **Swap Primary & Companion Displays** toggle.
  - Listens for secondary displays via `DisplayManager.DisplayListener`.
  - Automatically opens and restores `CompanionActivity` on the secondary display (`ActivityOptions.setLaunchDisplayId()` in its own task affinity so Screen 2 persists when a game opens on Screen 1) with automatic `CompanionPresentation` fallback on launcher start, resume, hot-plug, and **Home** press (`onNewIntent` / `onResume` / `CATEGORY_HOME`).
  - Orientation policy: `AUTO` locks sensor landscape with 2+ displays and allows free rotation on single-display phones (landscape = `SINGLE_LANDSCAPE`, portrait = `SIMULATED_DUAL_PORTRAIT`).
  - Non-blocking readiness checks for Default Home role, overlay permission (`SYSTEM_ALERT_WINDOW`), and system brightness permission (`WRITE_SETTINGS`), shown with plain-English prompts only when needed or from Settings.
- **Portrait dual-screen test simulator:** Exact **AYN Thor** hardware proportions and scaled logical density (`6.0" 16:9` top `853.33×480dp` + `3.92" 31:27` bottom `472.38×411.43dp` at `56.53%` physical width ratio via `AynThorSpecs`) above a 1:1 AYN Thor virtual controller deck (`L2`/`L1`, `R1`/`R2`, `SELECT`, `START`, `AYN`, `HOME`, `Back`, cross D-pad, `X`/`Y`/`A`/`B` diamond, and dual draggable cyan-ring analog sticks with `L3`/`R3` click pills).
- **Controller input router (`core/input/`):** Unified `ControllerCommand` stream handling D-pad, dual analog sticks & hat axis (with deadzone hysteresis and hold-repeat), analog triggers (`L2`/`R2`), `L3`/`R3`, `A`/`B`/`X`/`Y`, `L1`/`R1`, `Select`, `Start`/`AYN`, `Back`, and `Home`, plus optional toggleable LRA haptic detents.
- **Android system bridge (`core/system/`):** Installed app/game discovery and launching (`PackageManager`), streaming app auto-detection, live battery, Wi-Fi/Bluetooth status, clock, `AudioManager` media volume, brightness control (system write with window fallback), Android system settings/panel intents, and SAF ROM root folder URI picker persisted in DataStore.
- **Local storage (`data/local/`):** Production-ready Room schema (`ConsoleEntity`, `GameEntity`, `EmulatorProfileEntity`, `AppShortcutEntity`, `StreamShortcutEntity`) and Preferences DataStore (`ScreenModePreference`, display swap, preview placeholders toggle, haptics toggle, SAF root URI, overlay prompt dismissal, last seen version/changelog).
- **Quick Android Panel:** Lightweight slide-out blade (accessible from `Start` or top bar) with Wi-Fi, Bluetooth, brightness slider, volume slider, battery, clock, and System Settings.
- **Reusable card slots & hub ViewModels:** `HomeViewModel`, `LibraryViewModel`, `AppsViewModel`, `StreamingViewModel`, `CompanionViewModel`, `SettingsViewModel` with reusable `ConsoleFolderCard` (hardware photo + logo + metadata preview slot) and `GameBoxArtCard` components.
- **Pass 2 interface stubs (`data/remote/`):** Pure contracts for `RommClient`, `RetroAchievementsClient`, `ArtworkScraper`, `ConsoleCatalog`, and `AppUpdater`.
- **CI, Pre-Release pipeline & permanent signing:** GitHub Actions workflows (`.github/workflows/ci.yml` and `.github/workflows/release.yml`), permanent release APK signing stored strictly in encrypted GitHub Actions Secrets, and automatic `versionCode` increment (`100 + GITHUB_RUN_NUMBER`) active from `v0.1.0-alpha.1` onward.

### Pass 2A — Local Library, Catalog, Emulators, Artwork & Updater (Implemented in `v0.1.0-alpha.5`)
- `BuiltInConsoleCatalog` (`data/remote/impl/`): curated 20-platform catalog with release year, manufacturer, bio, short name, SAF folder aliases, ROM extensions, and Libretro system names.
- `SafRomScanner` (`core/system/`): scans the persisted SAF ROM root folder into Room (`consoles` and `games`), cleans display titles, skips multi-track `.bin` duplicates, and preserves favorites, play time, and cached artwork.
- `EmulatorPresetCatalog`, `EmulatorLauncher` & `PlaySessionTracker` (`core/system/`): curated Android emulator presets with install auto-detection, per-console override picker, platform-specific launch intents with SAF read grants, persistent Room favorites, and automatic play-time tracking on return.
- `ArtworkDiskCache` (`core/cache/`) & `LayeredArtworkScraper` (`data/remote/impl/`): offline-first cover/title artwork cache powered by Libretro Thumbnails public CDN and optional SteamGridDB API key, rendered via Coil `AsyncImage` in dumb `ui/` cards.
- `GitHubAppUpdater` (`data/remote/impl/`) & `ChangelogParser` (`core/system/`): GitHub Releases self-updater with pre-release opt-in, download progress, SHA-256 verification, `FileProvider` install, and offline post-update `CHANGELOG.md` **What's New** dialog.

### Pass 2B — Cloud Sync & Backup (Implemented in `v0.1.0-alpha.6`)
- `SimpleJson` (`core/json/`): shared pure-Kotlin JSON parser/serializer used identically on Android runtime and JVM unit tests.
- `HttpRommClient` (`data/remote/impl/`): read-only Client API Token authentication (`Authorization: Bearer rmm_...`), platform & paginated ROM sync (`v3`/`v4`/`v5` compatible), authenticated offline cover caching, and on-demand ROM downloads into the SAF folder.
- `HttpRetroAchievementsClient` (`data/remote/impl/`) & `RetroAchievementsModels` (`data/model/`): Web API profile summary, rank, points, recently played games, and unlocked achievement progress shown on the Companion screen.
- `LauncherBackupManager` & `LauncherBackupCodec` (`core/system/`): secret-free SAF JSON export/import of launcher settings, emulator defaults, pinned shortcuts, favorites, and play time (API keys and tokens excluded).

### Pass 3 — Art-First Console UI Redesign (Implemented in `v0.1.0-alpha.7`)
- Strictly inside `ui/` (zero changes to `data/`, `core/`, `viewmodel/`, `MainActivity`, `CompanionActivity`, or `LauncherActivityHost`):
  - `ConsolePlatformPalette` (`ui/theme/`): hardware-authentic dual-tone accents, era tags, and monograms across all 20 built-in consoles (plus custom `romm_*` fallback), launcher hubs, and streaming clients.
  - `AtmosphericBackdrop` & `ControllerGlyph` (`ui/components/`): crossfaded key-art backdrop with dual accent blooms, silk waves, bokeh motes, and sculpted button caps / legend bars.
  - Optical `FocusFrame` (`ui/components/`): GPU-scaled focus lift, sibling dimming, breathing halo glow, corner reticle ticks, and frosted rim highlight.
  - Redesigned hubs & Companion deck (`ui/screens/`): pinned Home Hero Stage with Continue Playing & Console Decks ribbons, platform-tinted Library spotlight, trigger-flanked Apps/Streaming bars, grouped Settings configuration deck, Companion diorama inspector & Ignition launch bar, and directional hub/blade transitions.
  - `ConsoleSoundEffects` (`ui/audio/`): pure-Kotlin `ConsoleWaveforms` procedural foley synthesizer and non-blocking `ConsoleUiSoundPlayer` (`MODE_STATIC` `AudioTrack`, auto-muted at media volume `0`).

### Pass 4A — Library Power Tools, Dual-Screen Companion & Emulator Workflows (Implemented in `v0.1.0-alpha.8`)
- Additive Room migration `v1 → v2` (`LauncherDatabase.MIGRATION_1_2`) adding per-game metadata columns (`customTitle`, `isHidden`, `overrideEmulatorProfileId`, `overrideRetroArchCore`, `discUrisJson`, `raGameIdOverride`, `guideUriOverride`, `guideBookmarkPage`, `notes`), `emulator_profiles.isCustom`, `app_shortcuts.playTimeMinutes`, plus `collections` and `collection_items` tables.
- `LibraryQueryEngine` & `MultiDiscGrouper` (`core/system/`): sorting, filtering (including Hidden visibility), smart collections (`All Favorites`, `Recently Played`, `Never Played`), custom collections, ranked cross-library search, and multi-disc / `.m3u` collapsing with disc selection.
- `GuideDocumentLoader` (`core/system/`): zero-permission SAF manual/walkthrough discovery (`manuals/`, `guides/`, per-game override) with `PdfRenderer` page viewer, scroll bookmarks, and `.txt`/`.md` reading.
- `HttpRetroAchievementsClient` (`data/remote/impl/`): cached per-console catalog matching, manual RA Game ID override, and on-demand trophy checklist refresh (zero background polling).
- `EmulatorPresetCatalog` / `EmulatorLauncher` (`core/system/`): per-game emulator & RetroArch core overrides, `SimpleJson`-backed `EmulatorLaunchMeta`, `STRATEGY_CUSTOM`, and Settings Custom Emulator Builder.
- `LauncherBackupManager` (`core/system/`): upgraded to **schema v2** (backwards-compatible with v1 backups; includes collections, custom emulators, app play time, and per-game metadata; API keys and tokens excluded).
- `CompanionScreen` (`ui/screens/`): live In-Game session banner with Home return and 6 touch tabs (`Desk`, `Trophies`, `Guide`, `Search`, `Notes`, `Quick`).

### Pass 4B — Richer Media, Themes/Soundscapes & Save Backup (Implemented in `v0.1.0-alpha.9`)
- Additive Room migration `v2 → v3` (`LauncherDatabase.MIGRATION_2_3`) adding nullable `clearLogoUrl`, `screenshotUrl`, and `videoUriOverride` columns on `games`.
- Extended `ArtworkDiskCache` (`core/cache/`) with `custom_` file protection (never overwritten by bulk refresh or deleted by default cache clear), stream import, and per-key deletion; upgraded `LayeredArtworkScraper` (`data/remote/impl/`) with clear logos (optional SteamGridDB), screenshots (`Named_Snaps`), `SimpleJson`-backed `SteamGridJsonParser`, and a cancellable bulk scrape queue (`BulkScrapeQueueState`).
- `VideoSnapResolver` (`core/system/`) & `HeroVideoSnapPlayer` (`ui/components/`): dwell-delayed muted looping Hero Stage video preview snaps from `videos/` or per-game SAF overrides.
- Built-in theme packs (`ConsoleThemePack` / `ConsoleThemeCatalog` / `LocalConsoleTheme` in `ui/theme/`): *Obsidian Glass*, *XMB Silk Wave*, *Handheld Minimal*, *Retro CRT Glow*, and *OLED Pitch Black*, applied consistently across Primary and Companion screens alongside `LayoutDensityPreset`, `HeroStageMode`, and custom fallback wallpaper.
- Procedural sound packs (`UiSoundPack` in `ui/audio/ConsoleSoundEffects.kt`) with independent SFX volume control, plus opt-in `AmbientBgmController` (`core/audio/`, **off by default**, seamless integer-cycle synth pad loop or SAF music folder, auto-paused on game launch / `onPause`).
- `SaveSnapshotManager` (`core/system/`): SAF emulator save folder registry, timestamped ZIP snapshot export/restore with optional bundled `launcher_backup.json` (schema v2 with backwards-compatible v1 and `alpha.8` v2 decoding, zero secrets), and strict Zip-Slip path sanitization.

### UI & Ergonomics Pass (`v0.1.0-alpha.10`–`alpha.12`)
- `ImmersiveModeController` (`core/display/`): default-ON edge-to-edge full-screen system bar hiding (`BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE`, API 30+ `LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS` / API 29 `SHORT_EDGES`) applied on `MainActivity` and `CompanionActivity`, persisted in DataStore (`immersiveModeEnabled`) and JSON backups (backwards-compatible default `true`), keeping top camera-cutout clearance strictly in `SIMULATED_DUAL_PORTRAIT`.
- **Unified Left Blade Overlay (`ui/components/LeftBladeOverlay.kt`):** replaced `TopHubBar` and `QuickAndroidPanel` with a frosted dark-glass `40%`-width left blade (`START` or left-edge swipe right) over a dimmed + blurred backdrop (`Modifier.blur(12.dp)` on Android 12+, deeper scrim on API 29–30). Hosts top vitals (clock, Wi-Fi, Bluetooth, battery), **Pages** (slimmed, left-aligned, vertically centered hub list, default tab on open), and **Quick Settings** (`LT`/`RT` or swipe right, plus contextual Apps Filter row on `Apps`).
- **Controller mapping & dedup (`core/input/`, `viewmodel/LauncherSessionCoordinator.kt`):** `ControllerInputRouter` deduplicates cross-source hardware `KeyEvent`/`MotionEvent` duplicates (`LT`/`RT` and analog stick/D-pad directions), while `LauncherSessionCoordinator` forwards `L1`/`R1` to the active hub's secondary action and `LT`/`RT` swaps Left Blade tabs.
- **Paged 5×3 Apps & 4×3 Games grids, titles & cleaner Companion:** pure-Kotlin `AppsGridLayoutMath` (15 unclipped tiles/page) and `GamesGridLayoutMath` (12 unclipped cards/page), headerless Consoles & Games pages, `StylizedPageTitle`, removed default placeholders, removed Companion border and top time/battery bar, and global `KeepGridItemVisible` / `KeepListItemVisible` auto-scroll helpers.

### 6-Page Hub Restructure & ES-DE Storage (`v0.1.0-alpha.13`)
- Replaced the hub roster with **6 hubs in exact order:** `Library`, `Apps`, `RomM`, `RetroAchievements`, `Downloads`, `Settings` (removed `Home` and `Streaming` hubs, ViewModels, and screens; default/fallback hub is `Library`).
- Added shared `/ConsoleFrontEnd/` root Android storage (`AppStorageManager`) adopting the **ES-DE** folder and media naming convention across ROMs, scraped artwork, videos, manuals, music, backups, and updates.

### Foundation Pass 1 (`v0.1.0-alpha.14`)
- Expanded built-in catalog and emulator presets from 20 to **52 ES-DE systems**, added **Internal + SD Card** combined library support with offline tracking, quiet automatic ROM scanning, automatic ES-DE `gamelist.xml` & media import, gradual D-pad/stick acceleration, `# / A–Z` alphabet jump bar with transparent scroll indicator, and `UI_GUIDELINES.md`.

### Foundation Passes 2–4 (`v0.1.0-alpha.15`, Room `v1 → v7`)
- **Foundation Pass 2 — RomM Queue & Offline RetroAchievements:**
  - Persistent, resumable sequential ROM download queue in Room (`DownloadQueueEntity` / `RomDownloadQueueManager`) with pause/resume/cancel/retry, partial-file resume, safe `PAUSED` restoration on restart, automatic Library `romUri` linking, RomM system filters & multi-select batch enqueue, and unified Downloads hub (also surfacing App Update & Artwork Scrape progress).
  - Offline RetroAchievements cache (`RaCacheEntity`, disk-cached badge icons) and MD5 ROM hash matching (`RomHashCalculator`, including single-ROM `.zip` archives) ahead of title fallback.
- **Foundation Pass 3 — Dual-Screen Controls & Input Layout:**
  - Configurable Top vs. Bottom Android app launching (global default in Settings, one-off launch on either screen, and per-app preferred display override).
  - Automatic bottom-screen blackout/dim during single-screen games (`CompanionDimPolicy` — skips `nds`, `3ds`, `wiiu`, and Android apps; tap anywhere to wake).
  - Global **Swap A/B & X/Y Buttons** toggle wired across physical controllers, the portrait virtual controller deck, and on-screen button prompts.
- **Foundation Pass 4 — Rich Metadata, Play Status, Surprise Me & Cleanup:**
  - Optional ScreenScraper API v2 login (MD5 lookup across all 52 systems; passwords/dev keys never exported in backups), ES-DE `<rating>` normalization, and RomM rich metadata (`developer`, `publisher`, `genre`, `players`, `rating` normalized `0.0f..5.0f`) persisted in Room `v7` and secret-free JSON backups.
  - `GamePlayStatus` (`NONE`, `PLAYING`, `BACKLOG`, `BEATEN`) badges, filters, smart collections, batch actions, and rich-field search.
  - **Surprise Me** random playable game picker (prefers local over cloud, skips hidden/offline, avoids immediate repeats).
  - Removed leftover Home/Streaming code (`StreamShortcut`, `StreamShortcutCard`, `Pass1PreviewCatalog`, `HeroVideoSnapPlayer`, `HeroStageMode`, `forStreamProvider`, `detectStreamingShortcuts`, `isPreviewPlaceholder`, and `"Pin to Home"` wording).

### Console-First Visual UI Redesign — UI Passes 1–4 (`v0.1.0-alpha.16`)
- **UI Pass 1 (Design System & Permissions):** Bundled **Space Grotesk** and **JetBrains Mono** fonts (`ui/theme/Type.kt`), theme packs incl. `OLED_PITCH_BLACK`, `LocalReduceMotion`, shared hardware controls (`ConsoleControls.kt`: segmented bars, mechanical sliders/switches, steppers, pulsing loader, modal frame, dark text field, pill buttons, floating prompts, whisper vitals), launch ignition chord + BGM fade-out + haptics, and 8-Permission Guided Setup (`PermissionModels.kt` / `PermissionsSetupOverlay.kt`) with quiet foreground transfer notifications (`TransferNotificationService.kt`).
- **UI Pass 2 (Library Collector's Stage & Drawers):** 4-slot **Continue Playing** shelf, **Collections** strip (`+ New Collection`), paged `4×2` **Console Decks** with 14 procedural hardware silhouettes (`ConsoleHardwareEmblem.kt`), uncropped physical game cases (`GameBoxArtCard.kt`), `LibrarySpotlightHeader.kt`, ~340ms `LaunchIgnitionOverlay.kt`, right-hand two-tab slide-in drawers (`ConsoleActionDrawer.kt`, `GameActionMenuDialog.kt`, `CollectionDialogs.kt`), and controller-operable `DiscPickerDialog.kt` & `SearchOverlayDialog.kt`.
- **UI Pass 3 (Bottom Companion Touch Desk):** Redesigned `3.92"` `CompanionScreen.kt` + `CompanionViewModel.kt` + `CompanionDeskModels.kt` + `CompanionVideoPreviewPlayer.kt` with synced lighting, sculpted 6-tab bottom dock, Collector Card with `520ms` dwell-debounced muted looping video clips, pinned Play/Download/Fav/Options/Random bar, Live Settings Help inspector, low-glare dark Guide reader (`Night Ink` PDF inversion, `-5/+5` jumps, `Mono`/`Prose`, font scaling, `Find`), and upgraded Trophies/Search/Notes/Quick tabs.
- **UI Pass 4 (Two-Pane Settings, Visual Hubs & Zero Stock Widgets):** Pure-Kotlin `Pass4HubModels.kt` (`SettingsPaneFocus`, `TrophyRoomMatcher`), two-pane 6-category `SettingsCategory` / `SettingsScreen.kt` with Emulator Readiness card, paged `4×3` `RommScreen.kt` storefront (`GamesGridLayoutMath`), artwork-matched `RetroAchievementsScreen.kt` Trophy Room + in-place full checklist (`LB`/`RB` filters), cover-art `DownloadsScreen.kt` with Active Transfer hero card, Android TV banner support in `InstalledAppInfo` / `AndroidSystemBridge` / `AppShortcutCard.kt`, polished `LeftBladeOverlay.kt` with OLED black and live count badges, and replacement of all remaining stock Material dialogs/inputs/buttons/checkboxes. Verified with **127 JVM unit tests across 26 suites** and zero lint errors (Room schema unchanged at `version = 7`).

---

Before adding a feature, check ARCHITECTURE.md and keep each change inside the right layer and pass.
