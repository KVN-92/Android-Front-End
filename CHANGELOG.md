# Changelog

## [Unreleased]

## [v0.1.0-alpha.27] - 2026-12-26

- **Full-height Companion keyboard:** Expanded the built-in controller keyboard to fill 100% of the second screen edge-to-edge (and docked across the bottom 58% in single-screen mode) with a slim preview bar, no horizontal scrolling on the top quick-bar, and `Start` always visible in the bottom legend.
- **Crisper key borders & larger bold letters:** Gave every keycap a sharper, higher-contrast chamfered border and distinct surface fill (including OLED Pitch Black), enlarged single-character keys (`17–18sp` bold, `22sp` on the Number Pad), and added a thicker bright accent outline on the focused key.
- **Context-aware symbols, smart focus & Number Pad:** Replaced the bottom-row `◄`/`►` buttons (`LB`/`RB` already moves the cursor) with the top 3 symbols for each field beside Spacebar, tailored the full-width top quick-bar per input type (`SERVER / IP` with `.` `:` `/` plus `http://`, `https://`, `192.168.`, `.com`, `.local`; `USERNAME`; `TOKEN / KEY` starting on **Paste** when empty; `NOTES`; and general titles/search), and added a dedicated **Number Pad** for numeric IDs starting centered on **5**.

## [v0.1.0-alpha.26] - 2026-12-26

- **Built-in controller keyboard (always on the second screen in dual-screen mode):** Pressing **A** on any text box now opens a built-in chamfered QWERTY keyboard designed for controllers (`A` types, `X` backspaces, `Y` inserts a space, `LB`/`RB` moves the cursor, `LT` cycles Shift/Caps Lock, `RT` toggles symbols, `Start` jumps to Done/Next/Search or submits, and `B` keeps your text and closes), complete with URL quick-keys, Paste, Clear, Revert, password eye toggle, sound/haptics, and USB/Bluetooth keyboard support. In dual-screen mode it always opens full-screen on the second screen (and wakes it if dimmed); in single-screen mode it docks cleanly along the bottom.
- **Redesigned Library landing page & folder settings:** Removed the top **Continue Playing** row and collections pill bar, added a top-left **Library** title matching Settings, and unified everything into paged etched folder cards in order: **All** → **Recent** (up to 15 games) → **Favourites** → Custom Collections → Console folders (with console tags shown on game cards inside multi-console folders, **Y** for Surprise Me, and **X** to rename or delete custom collections). Added **Library Folders** toggles in Settings to show or hide **All**, **Recent**, and **Favourites** plus a **New Custom Collection** button.
- **Standalone emulator game switching & Dolphin heads-up tip:** Fixed standalone emulators (Dolphin, DuckStation, NetherSX2/ARMSX2, melonDS, Azahar/Citra, Switch emulators, Pizza Boy, and others) dropping to their menu on the second launch by starting fresh tasks with refined launch intents and correcting Dolphin's launch screen. RetroArch launching stays untouched, and switching to a different game in Dolphin shows a brief heads-up tip if Dolphin holds onto its previous session.
- **Chamfered hardware plates replacing pill boxes:** Replaced rounded pill boxes across menus, controls, chips, badges, search fields, and dialogs with angled 45° chamfered hardware plates while keeping game box art cards, app icons, folder/modal frames, physical controller button glyphs, thin underlines, and small indicator dots unchanged.
- **Left Blade branding, slim tabs, borderless Quick Settings & center-glide rails:** Replaced `"GUIDE"` at the top of the Left Blade with the app logo and name (moving single-screen clock & battery beside Wi-Fi/Bluetooth), removed pill boxes from the `LT`/`RT` tab bar in favor of bare text with a thin animated accent underline, matched Quick Settings to the flat borderless vertically centered Pages style, and tightened both the Left Blade Pages list and Settings left categories rail so the focused/hovered icon and label glide smoothly to center.
- **App updates open on the primary top screen:** Android app-update installer prompts, "Install unknown apps" permission prompts, notification taps, and post-update app launches now explicitly target the primary top screen on dual-screen devices instead of appearing on the bottom screen.

## [v0.1.0-alpha.25] - 2026-12-26

- **Condensed Left Blade Quick Settings:** Made all Quick Settings rows, switches, and brightness/volume sliders thinner and tighter so the full Quick Settings list fits cleanly at a glance.

## [v0.1.0-alpha.24] - 2026-12-26

- **Removed background emulator closing, Shizuku integration, and Home suspend/resume:** Removed Shizuku, Enhanced Device Access, automatic/manual background emulator closing, the **Suspended Game** card, **PAUSED** badges, and **Close Running Game** so game launching stays simple and standard on Android.
- **Fixed alternating 2nd-attempt RetroArch launches:** When switching games while RetroArch 1.22 is already open in the background and it exits and bounces back to the launcher, the new game now automatically cold-boots on the same press instead of failing until the 3rd try.
- **Safer custom folder reset in Settings:** Pressing **Left** on a custom folder row no longer resets it by accident. Press **X** (or tap the **X Reset** pill) to open a confirmation dialog that defaults to **Cancel**.

## [v0.1.0-alpha.23] - 2026-12-25

- **First-try emulator game switching:** Automatically closes tracked background emulators before launching a different game (using Android's normal install-time background-close permission — zero manual user toggles required), keeps RetroArch's native process safe by omitting `CLEAR_TASK`, and automatically follows through on the same press if device firmware blocks background closing and RetroArch triggers its internal warm self-exit.
- **Home screen Suspend & Resume:** Pressing **Home** during a game suspends it onto a dedicated **Suspended Game** card in the top row of the Home screen with artwork, elapsed session time, **A Resume**, and **X Close** actions (saving earned play time without double-counting on resume); pressing **Home** while in Settings, Search, or a console folder returns to the main Home screen first, and pressing **Home** again from the main Home screen jumps straight back into the suspended game; quitting from inside an emulator clears the suspended card automatically.
- **Paused library badge & Close Running Game menu option:** Marks suspended games with a **PAUSED** badge on library tiles and places **Close Running Game** at the top of Game Options (**X** on regular tiles still opens Game Options so games are never closed by accident).

## [v0.1.0-alpha.17] - 2026-12-24

- **Borderless collapsible Settings rail & reorganized 6-category menu:** Replaced the boxed Settings rail with a flush-left transparent rail (`30%` expanded → `10%` icon-only on `A`, `B` expands back) separated by a crisp `2dp` vertical divider, reorganized all 43 settings into **Appearance & Audio**, **Display & Controls**, **Library & Emulators**, **Cloud & Services**, **Backups & Saves**, and **System & Updates**, removed boxes and per-row icons from the right pane, added icon-led uppercase accent sub-category headers with `1dp` fading underlines, and added full-width tinted focus rows with enlarged pop-out titles, focus-only expanded descriptions, and borderless inline controls.
- **Global vitals relocation & borderless idle-fade controller glyphs:** Removed the top-right clock/battery readout and bottom pill bar across all primary screens (relocating clock & battery to the **START Guide** in single-screen mode and the **Companion** screen in dual-screen mode), reclaimed header and bottom margins, and replaced bottom prompts with standalone theme-accented glyphs and one-word labels in fixed left (`LT/RT`, `LB/RB`, `Select`, `L3`) and right (`Start`, `R3`, `Y`, `X`, `B`, `A`) order that hide on controller input or touch mode and slowly fade in after a configurable idle delay (`0.5s`, `0.8s`, `1s`, `Always On`, or `Off`).
- **CI & automatic pre-release publishing:** Fixed CI debug signing fallback when `debug.keystore` is not present and configured automatic `v0.1.0-alpha.N` pre-release publishing on every push to `main`.

## [v0.1.0-alpha.16] - 2026-12-24

- **Collector typography, hardware controls & motion/OLED modes:** Bundled **Space Grotesk** display headings and **JetBrains Mono** aligned numbers, sculpted segmented progress bars, mechanical sliders, mechanical pill switches, `◄ Value ►` steppers, pulsing console loaders, ripple-free controls, **Reduce Motion** mode, true `#000000` **OLED Pitch Black** surfaces, quiet top-right clock and battery readouts, toggleable floating bottom controller prompts, and a warm launch ignition chord with smooth background-music fade-out and haptic feedback.
- **8-Permission Guided Setup Checklist & background transfer alerts:** Controller-navigable dark setup overlay split into **Essential** (*All Files Access*, *Default Home App*) and **Enhanced Experience** (*Nearby Devices / Bluetooth*, *Modify System Settings*, *Install Unknown Apps*, *Unrestricted Battery*, *Notifications*, *Display Over Other Apps*), plus quiet ongoing transfer notifications with **Pause** and **Cancel** buttons and a single completion summary.
- **Redesigned Library Collector's Stage & slide-in drawers:** 4-slot **Continue Playing** shelf, **Collections** strip (`+ New Collection`), paged `4×2` **Console Decks** with 14 etched hardware silhouettes across all 52 systems, uncropped physical game cases with minimal corner pips, **Library Spotlight Header** and ~340ms **Game Launch Ignition** animation, controller-operable disc picker and search overlays, and right-hand two-tab (`LB`/`RB`: *Quick* / *Details*) slide-in options drawers for games and Android apps.
- **Redesigned `3.92"` Bottom Companion Touch Desk:** Synced console accent lighting, sculpted 6-tab bottom dock with active top bar and availability dots, **Collector Card** with pause-delayed muted looping video previews (*Cover / Snap / Clip*) and pinned **Play / Download / Favorite / Options / Surprise Me** actions (working across both Library and RomM), automatic **Live Settings Help** inspector with `◄ / ►` stepping, low-glare dark **Guide** reader (**Night Ink** PDF inversion, `-5/+5` page jumps, `Mono`/`Prose` toggle, font scaling, and inline **Find**), and upgraded **Trophies**, **Search**, **Notes**, and **Quick** tabs.
- **Two-pane Console Settings, visual hubs & zero stock Android widgets:** Split **Settings** into a 6-category left rail (*Display & Input*, *Library & Storage*, *Emulators*, *Cloud & Trophies*, *Theme & Sound*, *System & Updates*) and right options pane (`LB`/`RB` switches categories, `B` steps back to categories) with an **Emulator Readiness** card; rebuilt **RomM** as a paged `4×3` cover-art storefront; upgraded **RetroAchievements** into an artwork-matched **Trophy Room** with an in-place **Full Checklist** page (`LB`/`RB`: *All / Locked / Unlocked*); added an **Active Transfer** hero card and cover-art thumbnails to **Downloads**; added wide **Android TV banner** support to **Apps** (`5×3`); polished the **Left Blade** with live *Downloads* and *Settings* badges; and replaced every remaining stock Android popup, text box, button, and checkbox with matching dark console controls.

## [v0.1.0-alpha.15] - 2026-12-24

- Added a persistent, resumable **RomM download queue** and expanded **Downloads** page: browse with system filter chips and multi-select batch downloading in RomM, run sequential downloads with pause, resume, cancel, retry, and partial-file resume, safely restore queued downloads as paused after app restarts, automatically link finished games into your Library, and view **App Update** and **Artwork Scrape** progress in one place.
- Added **offline RetroAchievements caching and file-fingerprint matching**: matches local ROMs (including single-ROM `.zip` files) by MD5 fingerprint before falling back to title matching, and caches your profile, game progress, trophy checklists, and badge icons locally for offline viewing.
- Added **Top vs. Bottom Android app launching** and **bottom-screen blackout during games**: pick a default launch screen (**Top** or **Bottom**) in Settings, launch one-off on either display or save a preferred screen per app, and automatically black out or dim the bottom Companion screen during single-screen games (keeping DS, 3DS, Wii U, and Android apps awake, with tap-anywhere to wake).
- Added a global **Swap A/B & X/Y Buttons** setting to switch between **AYN (A/B)** and **Xbox (B/A)** button layouts across physical controllers, the portrait virtual controller deck, and on-screen button prompts.
- Added **richer game details and optional ScreenScraper login**: connect an optional **ScreenScraper Account** in Settings to match games by file fingerprint across all 52 systems and pull descriptions, 5-star ratings, genres, developers, publishers, player counts, and artwork (alongside ES-DE `gamelist.xml` ratings and RomM details), displayed as wrapped detail chips on the Companion screen and preserved in secret-free backups (passwords and developer keys are never exported).
- Added **Playing / Backlog / Beaten** status tags and a **“Surprise Me”** random game picker: tag games individually or in bulk with card badges, filters, smart collections, and search by genre, developer, or publisher, and pick a random playable game with **Y** at the top of Library, from the Collections strip, from a game's options menu, or from the Companion screen (preferring downloaded local games and skipping hidden or offline entries).
- Cleaned up leftover old **Home** and **Streaming** shortcuts, preview placeholder cards, video snap helpers, and obsolete Home banner settings.

## [v0.1.0-alpha.14] - 2026-12-24

- Added **gradual navigation acceleration** when holding the D-pad or analog sticks, plus a far-right **`# / A–Z` alphabet jump bar** (`LT` / `RT` jumps letters) and transparent scroll bar for large Library, Apps, and RomM lists.
- Added **`UI_GUIDELINES.md`** summarizing design research from classic consoles, handheld systems, and modern emulation frontends to guide future visual redesigns.
- Added **Internal + SD Card combined library** support: connect an optional **SD Card / Extra ROM Folder** in Settings alongside `/ConsoleFrontEnd/ROMs` (internal copy wins duplicates; removing the SD card keeps play time, favorites, and notes with games dimmed as **SD OFFLINE**), plus a **New Downloads Folder** toggle (Internal or SD Card, saved in backups).
- Enabled **quiet automatic ROM scanning** on startup and after granting storage access, and stopped pre-creating empty media folders until artwork is actually saved.
- Added **automatic ES-DE media & `gamelist.xml` import** (box art, fanart, logos, screenshots, videos, manuals, clean titles, descriptions, and release years) from `/ConsoleFrontEnd/` or next to your SD card ROM folder without overwriting your own edits.
- Expanded built-in support from 20 to **52 ES-DE gaming systems** (with matching colors and RetroAchievements mappings where supported), including PS Vita, PS3, Game Gear, Sega CD, 32X, TurboGrafx-16/CD, Neo Geo, WonderSwan, Atari systems, classic home computers, PICO-8 (`.p8.png`), MS-DOS, ScummVM, and Windows / PC Ports.
- Expanded **Android emulator presets and launching** across all 52 systems with installed-first cycling, `.psvita` title-ID and PC shortcut support, and a graceful open-emulator fallback tip when direct ROM loading isn't supported.

## [v0.1.0-alpha.13] - 2026-12-24

- Reorganized the launcher pages to **Library**, **Apps**, **RomM**, **RetroAchievements**, **Downloads**, and **Settings** (removing the old Home and Streaming pages).
- Added a shared **`/ConsoleFrontEnd/`** folder in the root of Android storage (with optional custom folder overrides and quick reset buttons in Settings) so games, artwork, music, backups, and updates live in one easy-to-reach place.
- Adopted the **ES-DE folder and media naming layout** across scanning, scraping, RomM downloads and covers, custom art, preview videos, and manuals (`ROMs/<system>/`, `downloaded_media/<system>/{covers,fanart,marquees,screenshots,videos,manuals,custom}` with `.nomedia`, `music/`, `backups/`, and `updates/`), while protecting videos, manuals, custom images, and `.nomedia` when clearing cached images.
- Documented the Pass 5–8 roadmap in `ARCHITECTURE.md`.

## [v0.1.0-alpha.12] - 2026-12-23

- Converted the **Apps** screen into a strict **5×3 paged grid** (15 full unclipped tiles per page) — moving past row 3 advances cleanly to the next 3 rows via controller D-pad/stick, vertical touch swipe, or clickable page dots.
- Removed the headers on both the **Consoles** and **Games** pages in Library, and converted **Games** into a matching **4×3 paged grid** (12 full unclipped cover cards per page) with configurable card footer height so zero tiles get cut off.
- Added a stylized **top-left page title** to **Home**, **Apps**, **Streaming**, and **Settings** (with **Consoles** and **Games** kept headerless as requested).
- Removed layout-preview placeholder consoles and games by default so the launcher starts clean until you scan a ROM folder or sync RomM.
- Fixed **double movement** when using **`LT` / `RT`** triggers or **analog sticks** by deduplicating simultaneous `KeyEvent` and `MotionEvent` inputs from the same physical press while keeping rapid D-pad taps instant.
- Removed the outer box border and top time/battery bar from the **Companion** screen, and slimmed down the **Pages** list spacing inside the **Left Blade** menu.

## [v0.1.0-alpha.11] - 2026-12-23

- Fixed an **in-app updater bug** where GitHub returning releases out of order could make **Settings → Check for App Updates** report *"You're up to date"* instead of finding the newest build. The updater now scans all returned releases (up to 30) and always selects the highest newer version.

## [v0.1.0-alpha.10] - 2026-12-23

- Enabled **full-screen immersive mode by default** across both displays, hiding Android status and navigation bars edge-to-edge (swipe an edge to peek), keeping top camera-cutout clearance in Portrait Dual-Screen testing mode, and adding an **Immersive Full-Screen Mode** toggle in Settings (included in JSON backups).
- Replaced the top hub bar, top-right status/Guide pills, and right-side Quick Panel with a unified frosted **Left Blade menu** (`40%` width, dimmed and blurred backdrop on Android 12+) opened with **`START`** or a **left-edge swipe right**: shows time, Wi-Fi, Bluetooth, and battery at the top, always opens on **Pages** (left-aligned and vertically centered with your current page pre-focused), and swaps cleanly to **Quick Settings** via **`LT` / `RT`** or swiping right again (plus a contextual **Apps Filter** row when on Apps).
- Repurposed **`LB` / `RB`** for in-page navigation and filtering (Apps switches *All Apps / Games Only*; Library switches *Collections / Console Decks* or cycles *Sort / Filter* inside a system; Settings jumps ±5 rows) while keeping **`SELECT`** for *Settings ↔ Home*.
- Renamed the Companion screen's **"Guide"** button label to **"Menu"**.
- Redesigned the **Apps** screen with no header bar and a locked **5×3 scaling grid** (15 clean console tiles visible with icon, 1-line title, and pin icon only — zero cut-off rows).
- Added **focus-following auto-scroll** across **Apps**, **Library**, **Home**, **Streaming**, **Settings**, the **Emulator Profiles** dialog, and the **Left Blade** menu so your controller highlight never moves off-screen.

## [v0.1.0-alpha.9] - 2026-12-23

- Added **richer game media** including clear logos (when using an optional SteamGridDB key), gameplay screenshots, a **Cover/Snap toggle** on the Companion desk, and a cancellable **Artwork Scrape Queue** in Settings (*Missing Only* or *Refresh All*).
- Added **custom local media pickers** inside the per-game Options menu (`X`) so you can attach your own box art, hero banner, clear logo, or video snap — custom picked images are safely protected from bulk refreshes and normal cache clears.
- Added muted, looping **Hero Stage video preview snaps** that automatically load after a brief pause on games with matching clips in your `videos/` folder (or a per-game override).
- Added **5 built-in console theme packs** (*Obsidian Glass*, *XMB Silk Wave*, *Handheld Minimal*, *Retro CRT Glow*, and *OLED Pitch Black*), **Layout Density presets** (*Cozy*, *Balanced*, *Compact*), **Hero Stage modes** (*Full*, *Compact*, *Hidden*), and a **custom fallback wallpaper** picker.
- Added selectable **UI sound packs** (*Obsidian Tactile*, *Glass Chime*, *Retro Click*, *Mute*) with an independent SFX volume control, plus **opt-in Ambient Background Music** (**off by default**) featuring a seamless built-in synth pad or your own SAF music folder that auto-pauses when launching games or leaving the launcher.
- Added **Emulator Save Folder ZIP Snapshots** in Settings to pack registered save folders (plus an optional secret-free `launcher_backup.json`) into timestamped ZIP archives and restore them safely with path protection.
- Upgraded local storage (`v2 → v3`) with an additive database migration preserving all existing games, notes, collections, and progress, and kept JSON backups compatible with earlier v1 and v2 exports.

## [v0.1.0-alpha.8] - 2026-12-23

- Added **Collections** at the top of Library with automatic smart lists (*All Favorites*, *Recently Played*, *Never Played*) and custom playlists you can create, delete, and pin to Home (supporting both ROMs and Android games/apps).
- Added **Cross-Library Search** (`L3` or Search tab) spanning consoles, games, and Android apps — opening a touch search tab on Screen 2 in dual-screen mode and a clean search overlay on single-screen devices.
- Added **Sort & Filter** (`L2` / `R2`), **Batch Multi-Select** (`R3` to hide, scrape artwork, or add multiple games to a collection at once), and **Multi-Disc Grouping** that collapses Disc 1/2/3 and `.m3u` sets into one card with a disc picker.
- Added a unified **Per-Game Options Menu (`X`)** for Launch / Choose Disc, Favorite (`Y` stays instant toggle), per-game emulator or RetroArch core override, collections, cover art lookup, local manual attachment, custom display title, RetroAchievements Game ID override, scratchpad notes, and hide/unhide.
- Upgraded **Screen 2 Companion** into a 6-tab live desk (*Desk*, *Trophies*, *Guide*, *Search*, *Notes*, *Quick*) with a live In-Game session banner and one-tap Home button, an on-demand RetroAchievements trophy checklist, an offline PDF/TXT/MD manuals reader (from `manuals/` or `guides/` with saved PDF page bookmarks), and per-game notes.
- Added a **Custom Emulator Builder** inside Settings → Emulator Profiles so you can register any installed Android app and launch action without losing it on future preset refreshes, plus Home pinning and play-time tracking for Android games and apps.
- Upgraded **Room storage (`v1 → v2`)** with seamless additive migrations and upgraded **JSON Backup to schema v2** (still backwards-compatible with v1 backups and still excluding all API keys and tokens).

## [v0.1.0-alpha.7] - 2026-12-23

- Redesigned every launcher screen with an art-first console look: deep obsidian glass surfaces, subtle flowing wave backdrops tinted to the active system or game art, and cleaner display and status typography.
- Added authentic dual-tone colors, era labels, and crisp fallback cover plates for all 20 built-in consoles, custom RomM systems, launcher tabs, and streaming apps so every tile looks distinct even before artwork downloads.
- Upgraded controller focus and navigation feedback with smooth lifted cards, outer corner glow ticks, breathing highlights, sculpted button icon legends (`A`, `B`, `X`, `Y`, `LB`/`RB`, `L2`/`R2`, `START`), and smooth slide/fade transitions between hubs and the Quick Panel.
- Rebuilt the Home screen around a pinned Hero Stage spotlight above scrollable Continue Playing and Console Decks ribbons, refreshed the Library, Apps, and Streaming headers, and grouped Settings into clean sections with icons and status pills.
- Redesigned the Companion screen as a tactile dual-screen desk with a cover inspector card, RetroAchievements trophy summary, quick toggles, and a full-width Play / Download & Play launch bar.
- Added soft built-in console navigation sounds (focus ticks, confirm/back chimes, and panel swooshes) that automatically mute when your media volume is turned down to zero.
- Updated the portrait dual-screen simulator frame styling without changing the exact AYN Thor screen sizes or enlarged virtual controller layout.

## [v0.1.0-alpha.6] - 2026-12-23

- Added **RomM** server integration using a read-only Client API Token: test and save your server in Settings, sync systems, descriptions, and offline cover artwork, and see cloud-hosted games marked with a `CLOUD` badge.
- Added one-tap **Download & Play** for RomM cloud games from Home, Library, and the Companion screen, saving downloaded games into your chosen ROM folder and keeping them safe across local rescans.
- Added **RetroAchievements** account syncing in Settings to display your username, points, rank, latest achievement, and matching game progress right on the Companion screen.
- Added **JSON backup export and restore** in Settings so you can safely save and restore your display preferences, emulator picks, pinned apps, favorites, and play time (private API keys and tokens are never included in backups).
- Completed all 5/5 Pass 2 service integrations (`RomM`, `RetroAchievements`, `Artwork`, `Catalog`, and `Updater`).

## [v0.1.0-alpha.5] - 2026-12-23

- Added a built-in catalog for 20 classic and modern gaming systems with release years, makers, descriptions, and common folder names.
- Added local ROM folder scanning in Settings to find your games automatically, clean up filenames, avoid duplicate disc tracks, and keep your favorites, artwork, and play time across rescans.
- Added built-in Android emulator profiles with automatic install detection, a per-console emulator picker in Settings, direct game launching from Home, Library, and the Companion screen, persistent favorites (`Y`), and automatic play-time tracking when you return to the launcher.
- Added automatic cover and title artwork downloading saved offline on your device (with optional SteamGridDB API key support in Settings), on-demand cover lookup (`X`), live cache size display, and a clear-cache option.
- Added an in-app GitHub Releases updater with an "Include Pre-Releases" toggle (on by default), download progress, checksum safety verification, and guided Android install permission handling.
- Added a controller-friendly "What's New" dialog that appears once after updating using the bundled changelog and can be opened anytime from Settings.

## [v0.1.0-alpha.4] - 2026-12-23

- Enlarged all virtual controller buttons, triggers, D-pad directions, face buttons, system buttons, and analog joysticks to fill the controller deck and remove wasted empty space.

## [v0.1.0-alpha.3] - 2026-12-23

- Updated portrait dual-screen testing mode to match the exact **AYN Thor** screen proportions and layout scaling: 6.0" `16:9` top screen and 3.92" `31:27` bottom screen scaled to the real 56.5% physical width ratio.
- Rebuilt the bottom virtual controller to match the full **AYN Thor** layout: stacked `L2`/`L1` and `R1`/`R2` shoulders, draggable left and right cyan-ring analog joysticks with dedicated `L3`/`R3` click buttons (plus quick-tap center support), cross D-pad, `X`/`Y`/`A`/`B` diamond (Thor layout), `SELECT`, `START`, `AYN`, `Home`, and `Back` buttons.
- Wired every physical and virtual button to the same actions across all launcher screens and the Quick Android Panel (including `X` to inspect/open, `Y` to favorite or refresh, `L2`/`R2` for filters/page steps/sliders, `L3`/`R3` to jump lists or sliders, `Select` for Settings, `AYN`/`Start` for the Quick Panel, and right stick for navigation or brightness/volume).
- Replaced deprecated arrow icons in the D-pad with crisp drawn directional triangles.

## [v0.1.0-alpha.2] - 2026-12-23

- Fixed a startup crash that caused the app to close immediately after opening on Samsung and other Android devices.
- Added extra startup safety checks around screen brightness, volume monitoring, orientation changes, and secondary display detection.

## [v0.1.0-alpha.1] - 2026-12-23

- Added `ARCHITECTURE.md` mapping the app's strict layer rules and the Pass 1, Pass 2, and Pass 3 plan.
- Set up the native Android project for **Console Front-End** (`com.kvn92.androidfrontend`) with Kotlin, Jetpack Compose, local database tables, and saved settings.
- Configured the app as a selectable Android Home launcher with the permissions needed for finding apps, showing a second screen, controlling brightness, and future updates.
- Built the working dual-screen and single-screen engine with automatic detection, manual mode switching, a display-swap option, and automatic second-screen recovery when pressing Home.
- Added portrait-mode dual-screen simulation on phones with the main screen on top, the exact same touch companion screen in the middle, and a testing-only virtual controller at the bottom.
- Added unified controller navigation (D-pad, thumbstick, A to confirm, B to go back, LB/RB to switch tabs, Start for the quick panel, and Home to reset) with gentle optional vibration clicks and safe back behavior that never closes the launcher.
- Added a slide-out Quick Android Panel with live battery, clock, Wi-Fi, Bluetooth, media volume, screen brightness, and System Settings access.
- Added real Android app and game discovery and launching in the Apps tab, automatic detection of installed streaming apps in the Streaming tab, and a saved ROM folder picker in Settings.
- Added reusable console folder cards (with hardware photo, logo, and info slots) and game box-art cards with toggleable preview slots on Home and Library.
- Added empty Pass 2 interface placeholders for RomM, RetroAchievements, artwork scraping, console info, and self-updating without fake data or UIs.
