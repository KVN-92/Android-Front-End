# Changelog

## [Unreleased]

### Changed
- **Super-Thin Sub-Pixel Micro-Hairline Outlines for Console & Game Logos (`LogoMicroOutlineMath`):** Replaced thick multi-pass `SRC_OVER` ~`2.5–3.5px` logo sticker borders with a single alpha-capped `PorterDuff.Mode.SRC_IN` dilation pass (`0.48–0.82px` radius, `0.42%` height fraction, 8-tap sub-pixel mask) shared across `AlphaTrimAndOutlineTransformation` (`v4`) and `GameLogoSmartTrimAndOutlineTransformation` (`v2`), plus tuned AGSL GPU shader/effect constants (`LOGO_OUTLINE_AGSL`, `LogoOutlineGpuEffectCache`). Dark-ink game logos and colored console wordmarks remain crisp and legible on dark/OLED and light surfaces without chunky outer edges.
  ![Real ArcDS capture showing super-thin sub-pixel micro-hairline outlines on the Chrono Trigger game logo and Super Nintendo console wordmark](docs/changelog/v0_1_0_alpha_87_super_thin_logo_outlines.webp)

### Fixed
- **RomM & Credential Login Controller Keyboard Focus, Back-Swipe Unwind & Field-Switch Crash Fix:**
  - **Dual-Screen & Hybrid-Mode Controller Input:** Kept Screen 2 focusable while the launcher is in the foreground (`CompanionFocusabilityPolicy`) so opening the console keyboard on AYN Thor no longer strands gamepad focus on Display 1; guarded redundant `ensureCompanion` relaunches; switched `ConsoleDarkTextField` from `latestIsDualScreen` to `!latestIsTouchOnly` so Hybrid Mode opens the controller-friendly `ConsoleControllerKeyboardPanel` instead of touch-only Gboard; and added native-IME session callbacks on `ConsoleKeyboardController` (`isNativeImeOpen`, `registerNativeImeSession`, `unregisterNativeImeSession`) so D-Pad/confirm/back seamlessly hand off to the controller keyboard or close cleanly.
  - **Compose 1.7 `FocusInvalidationManager` Crash & Back-Swipe Handling:** Bound `BasicTextField` to a dedicated internal `FocusRequester`, moved `textFieldValue` sync into `LaunchedEffect(value)`, deferred `BasicTextField` teardown past the current frame via `withFrameNanos` instead of flipping state inside `.onFocusChanged`, added top-priority `BackHandler`s and `WindowInsets.ime` edge back-swipe detection (gating `SettingsCredentialPages` back handlers on `!isConsoleKbOpen && !isNativeImeOpen`), removed unused `FocusRequester` plumbing in `SettingsCredentialPages` and `ServiceSplitLoginPage`, added a compact `"System KB"` header chip next to `B Keep & Close`, and reused surface-scoped `ConsoleUiSoundPlayer` instances across `PrimaryLauncherSurface` and `BoundCompanionSurface`.
  ![Real ArcDS capture of RomM Server & Login with the controller-friendly ConsoleControllerKeyboardPanel, quick-fill URL row, System KB toggle chip, and B Keep & Close header](docs/changelog/v0_1_0_alpha_87_romm_controller_keyboard_login.webp)

## [v0.1.0-alpha.86] - 2027-01-01

### Added
- **100% Real-World 3D Physical Case Lips & Opening Edges (`PhysicalBox3DRenderer`):** Upgraded 3D game boxes across Carousel and Bookshelf Pull-Out to frame paper sleeves inside authentic thin console-colored outer plastic shell lips (Xbox green, PS4/PS5 blue, Switch crimson, Wii/3DS white, Wii U sky blue, PS2 navy-black, GameCube charcoal, DS slate, PS1/Dreamcast acrylic jewel, PSP UMD polycarbonate, Sega matte black; Cardboard full-bleed) paired with cached perspective-mapped procedural `RIGHT_EDGE`, `TOP_EDGE`, and `BOTTOM_EDGE` textures showing thumb-pull opening scoops, clasps, GameCube lock notches, jewel tray teeth ridges, UMD cradles, and cardboard tuck-flaps.
  ![Real ArcDS capture of rotated 3D game cases showcasing Xbox green keepcase, Switch crimson lip, GameCube lock notch, and PS1 acrylic jewel tray edges](docs/changelog/v0_1_0_alpha_86_real_3d_case_edges.webp)
- **Dual-Color Prominent Box-Art Animated Backdrops (`ArtworkProminentColorExtractor`):** Added a pure-Kotlin 24-bin HSV color extractor that pairs each console's primary accent (`~60%`) with a contrasting vibrant hue pulled from the active game's box art (`~40%`), choosing `#2`/`#3` hues whenever `#1` sits within `28°` of the console color. Wired seamlessly across Dual-Screen, Single-Screen Game Library (`artUrl = null` whenever animated backgrounds are active), Active-Game Screen 2, Bookshelf, and RomM Cloud, with ~35–50% brighter beams/waves while keeping unlit OLED pixels strictly `#000000` black.

### Changed
- **Progressive Inward Carousel Angling, Wider Stage Spotlight & Darker Unfocused Falloff:** Smoothly angled unfocused Carousel cards progressively inward (`0° → 38° → 50° → 60° → 68°`, horizontal & vertical), widened overhead stage spotlights and elliptical floor pools (`~1.38×` hero width), darkened unfocused cards (`0.58 / 0.78 / 0.87 / 0.93`, Grid unfocused `0.78`), reduced white surface sheen by ~60% (including baked 3D console hardware relief), and finished console cards with a clean, uncomplicated radial tint fade plus subtle cached `64×64` matte grain (`ConsoleSimpleCardFinish`).
  ![Real ArcDS capture of the Console 3D Carousel showing progressive inward angling, wider soft stage spotlight, deeper unfocused falloff, matte-tinted console slabs, and dead-centered SNES wordmark](docs/changelog/v0_1_0_alpha_86_progressive_carousel_lighting.webp)
- **Large Top-Right Screen 2 Game Logo, Smart 1px Contrast Borders & Frameless 3-Column Console Telemetry:** Expanded Screen 2's top-right Game Clear Logo to ~50% height above a crisp 2-tier dossier (`Developer • Year` + `Genre / Metacritic / Rating / Discs / RA`), baked razor-thin ~1px opposite-contrast borders directly inside Coil transformations (`0` per-frame GPU FBOs) for game logos and colored/folder/custom/cross-polarity console logos (keeping pure white-on-dark and pure black-on-light logos sharp), and replaced inline console metadata with a frameless 3-column stylized telemetry strip (`MANUFACTURER | RELEASED | GAMES`) auto-fitted onto one screen.
  ![Real ArcDS capture of the expanded Screen 2 Game Showcase with large outlined Clear Logo alongside frameless 3-column stylized Console Telemetry and 4 Essential Games](docs/changelog/v0_1_0_alpha_86_screen2_dossier_and_console_stats.webp)
- **Non-Cropping Aspect-Morphed Box Art & Wrap-Tight Grid Tiles:** Added `GameCoverAspectCache` and `ConsolePhysicalCatalog.resolveMorphedBoxAspect(...)` so 3D boxes and Carousel cards morph smoothly to each cover's true uncropped aspect ratio (e.g., square JP PS1 vs tall NA longbox), while Grid cells align rows cleanly and wrap each card tightly to its own uncropped cover ratio.

### Fixed
- **Unstuck Console & Game Top Logos (+ Frozen Scroll State):** Fixed an unkeyed `isActivelyScrolling` `derivedStateOf` latch in `ReelCarousel.kt` that kept `isSettledAtFocus` stuck false after the first step (freezing top logos, reflections, and `BackdropMotionCoordinator`). Keyed it on `(safeFocused, count, infiniteLoop)` and passed `focusedItem` directly to `SmoothLogoCrossfadeTransition`.
- **Zero-Glitch Right-Stick Slight-Press 3D Takeover:** Unified the `0.14f` radial deadzone with a smooth cubic response curve (`applyCubicStickResponse`), synchronously pre-seeded bitmaps from Coil `MemoryCache`, gated 3D canvas swap on real displacement (`>0.35°` / `>1.005×`), matched 2D/3D plastic lips 1:1, and kept floor shadow & reflection alive during inspection.
- **Zero YouTube Play Button Flash:** Layered an opaque poster shield above `CompanionYouTubeEmbedPlayer` at `zIndex(2f)`, held native `webView.alpha = 0f` until active playback advances past `0.62s`, and auto-nudged `CUED` / `UNSTARTED` players.
- **Screen 2 Touch-Scroll Snap-to-Top Fix + 8s Auto-Resume:** Isolated `scrollState.scrollTo(0)` strictly to `gameKey` changes so lifting your finger no longer jumps back to the top; auto-scrolling now pauses for `8` seconds after manual touch/fling/stick scrolling before gently resuming downward from the current offset.

## [v0.1.0-alpha.85] - 2027-01-01

### Added
- **Alphabetical Games-Only Bookshelf View (`BookshelfGameLibrary`):** Added a new **`BOOKSHELF`** library view exclusively for game lists (Local Library & RomM Cloud — intentionally excluded from Console decks), organizing titles across physical wooden/acrylic shelves grouped alphabetically (`#`, `A`–`Z`) with `Large` (2 shelves), `Medium` (3 shelves), and `Small` (4 shelves) densities. Renders authentic console-proportioned vertical spines (`ConsolePhysicalCatalog`, `Scale.FIT` artwork or console-branded procedural spines), peeks the focused spine out under a tight accent halo, and implements a tactile **2-step launch flow**: pressing **`A`** pulls the 3D box off the shelf (leaving an empty recessed gap) into a tight spotlight inspection stage (`Right Stick` 360° 6-sided rotation, `LT`/`RT` zoom, Single-Screen side dossier or synchronized Dual-Screen Screen 2 showcase), pressing **`A`** again launches the game, and pressing **`B`** slides it cleanly back onto the shelf.
  ![Real ArcDS capture of the Alphabetical Bookshelf view showing shelves B, C, and D with console-proportioned game spines, peeking Chrono Trigger focus highlight, and shelf HUD header](docs/changelog/v0_1_0_alpha_85_bookshelf_shelves.webp)
  ![Real ArcDS capture of the 2-step Bookshelf Pull-Out 3D Box Stage with Chrono Trigger pulled off Shelf C under a tight overhead spotlight beam alongside the Single-Screen info dossier and A Launch / B Return pills](docs/changelog/v0_1_0_alpha_85_bookshelf_pullout_3d.webp)
- **Surgical 5-Layer Pinpoint Stress Test & Dated/Timed Log Folders:** Upgraded the Developer Stress Test (`FullAppStressTestRunner`, `NativeSystemProbes`, `PinpointTelemetry`) into a zero-I/O, 5-layer bottleneck profiler featuring a dedicated 6-second hands-off **`IDLE_BASELINE`** phase (11 phases total, `~51s`), **5 targeted 6–8s fast probes** selectable with D-Pad Left/Right (`Idle Baseline`, `Console Carousel`, `Game List & Bookshelf`, `App Drawer`, `Settings & Blades`), simultaneous **Screen 2 `FrameMetrics`** jank capture, Linux `/proc/self/task` **Top CPU Thread** attribution, `/proc/self/smaps` **Native RAM Subsystem Map** (`WebView/Chromium`, `GPU/Gralloc`, `Skia/HWUI`, `Bitmaps`, `ART/DEX`, `SQLite/Other`), Coil oversized/duplicate artwork auditing, R8-safe recomposition counters, fair baseline-contaminated vs phase-delta grading, ranked **`#1–#5` Root-Cause Culprits**, a 2-tab **`FullAppStressScorecardModal`** (`LB` Overview & Phases | `RB` Pinpoint Profiler + `START` Re-Test Worst Phase), and automatic saving of all 5 artifacts (`stress_pinpoint_report.txt`, `stress_test_report.txt`, `stress_test_run.json`, `performance_metrics.log`, `diagnostics_bundle.txt`) inside a dedicated dated/timed folder `/ArcDS/logs/stress_test_YYYY-MM-DD_HH-mm-ss[_probe]/`.
  ![Real ArcDS capture of the upgraded Surgical Pinpoint Scorecard modal on the Pinpoint Profiler tab showing A+ 96/100 score, VS PREV deltas, Active Visual Quality Invariants, Ranked Culprits, Native RAM Subsystem Map, Top CPU Threads, and dated log folder path](docs/changelog/v0_1_0_alpha_85_pinpoint_stress_scorecard.webp)
- **"Direct Videos Only (Low-RAM)" LaunchBox Video Option:** Added a toggle in **LaunchBox Options** (`directVideosOnlyLowRam`, default `false` so YouTube trailers remain enabled out of the box) for users who want strictly native `MP4`/`WebM` previews with zero Chromium WebView memory overhead.

### Changed
- **Tight Focused `~1.05×` Stage Spotlights & Lowered Horizontal-Box Top Logos:** Tightened overhead spotlight beams and elliptical floor pools in both `CardSurfaceLighting` (`AgslStageSpotlightBackend` + gradient fallback) and Grid View (`drawGridStageHaloAndShadow`) to ~`1.05×` focused card width with crisp edges and zero light bleed onto flanking neighbors. Dynamically lowered and vertically dead-centered top game Clear Logos (`solveTopLogoPlacementDp` / `CAROUSEL_TOP_HORIZONTAL`) for horizontal box geometries (`SNES`, `N64`, `GBA`, etc.) while keeping tall DVD/CD cases unchanged.
  ![Real ArcDS capture of the Console 3D Carousel showing the tightened ~1.05x overhead stage spotlight beam and crisp elliptical floor pool isolating the Super Nintendo card and dead-centered SNES wordmark with zero spill onto flanking consoles](docs/changelog/v0_1_0_alpha_85_tight_spotlight_carousel.webp)
- **Uncropped `100%`-Fit Video Previews & Chrome-Free YouTube Playback:** Replaced cropped `CENTER_CROP` video preview scaling with exact `computeFitInsideScale` letterboxing so the full video frame is always visible without zoom/crop, upgraded `VideoPreviewUrlResolver` to prioritize direct `MP4`/`WebM` streams over YouTube embeds when both exist, and replaced per-game YouTube `WebView` instances with a single reused, chrome-free `ArcDsYouTubeWebViewHost` singleton (`controls=0&disablekb=1&fs=0&iv_load_policy=3` + clean touch/HUD suppression) that hides YouTube's pause and scrubber overlay while keeping peak WebView RAM capped across rapid browsing.

### Fixed
- **Onboarding Controller Navigation & Deferred Post-Update "What's New":** Fixed a modal-priority collision where post-update **What's New** opened hidden beneath the Onboarding Wizard (`zIndex(35f)`) and silently swallowed all gamepad inputs. `LauncherSessionCoordinator` now prioritizes Onboarding ahead of What's New, defers What's New automatically until Onboarding finishes or closes, binds **`SELECT`** to Skip/Close, keeps the options list anchored at the bottom when focusing **Continue**, and live-previews the highlighted controller layout diamond on Step 1 as you step with D-Pad Up/Down.
- **Authentic Console Button Diamond Positions, Colors & Confirm/Back Legends (`ControllerGlyph`):** Fixed scrambled button positions and colors across **Nintendo**, **Xbox**, **PlayStation**, and **AYN** layouts (`ControllerGlyphSpecResolver.faceDiamondFor`). **Nintendo** now displays authentic Super Famicom/SNES solid colored caps (`X` Blue Top, `Y` Green Left, `A` Red Right, `B` Yellow Bottom), **Xbox** uses sleek Xbox Series dark matte caps with luminous colored letters (`Y` Yellow Top, `X` Blue Left, `B` Red Right, `A` Green Bottom), **PlayStation** uses dark matte caps with colored icons (`△` Green Top, `□` Pink Left, `○` Red Right, `✕` Blue Bottom), **AYN** uses handheld layout (`X` Top, `Y` Left, `A` Right, `B` Bottom), and global in-app prompts no longer double-swap Confirm/Back glyphs for Xbox or PlayStation (`Green A` / `Blue ✕` = Confirm, `Red B` / `Red ○` = Back), paired with a live Confirm/Back readout below the Step 1 diamond.
  ![Real ArcDS capture of Onboarding Step 1 Controls showing the corrected Xbox Series dark-cap diamond with Yellow Y top, Blue X left, Red B right, and Green A bottom, live Confirm/Back readout, 5 clean controller presets, and SELECT Skip legend](docs/changelog/v0_1_0_alpha_85_onboarding_controls.webp)
- **Software-Canvas AGSL & Reflection Guarding:** Added `isHardwareAccelerated` guards on `AgslCardLightingBackend`, `AgslStageSpotlightBackend`, `AgslBackdropShaderBackend`, and `ReelCarousel` `drawLayer(reflectionFaceLayer)` so software snapshots, accessibility captures, and Compose previews fall back cleanly without `IllegalArgumentException`.

### Removed
- **Sega Dreamcast Button Glyphs:** Removed Sega Dreamcast from `ButtonGlyphStyle`, `ControllerLayoutPreset`, and `ControllerGlyph` (existing preferences safely migrate to `AYN`).

### Performance
- **Zero-Regression AYN Thor GPU, RAM & CPU Optimization Sweep:**
  - **Baked 3D Console Relief (`0` FBOs):** Baked shadow, depth rim, and specular emboss passes directly inside `ConsoleHardware3DReliefTransformation` so `ConsoleReliefPainterBox` draws a single GPU texture blit per console card instead of 4 layered passes.
  - **Center `±2` Reflections & Unified `Scale.FIT` Artwork Decodes:** Restricted live mirrored floor reflections strictly to the center `±2` cards (freezing recording during fast scroll) and unified Carousel/Grid/Companion decode bounds (`512px` covers, `384px` spines/thumbnails, `Scale.FIT`) to cut redundant decodes and VRAM churn.
  - **Paced Dual-Screen `DUAL_SPOTLIGHTS` & Zero-Relayout GPU App Drawer:** Switched `DUAL_SPOTLIGHTS` to cached unit radial brushes paced at `15` FPS (Primary) / `10` FPS (Screen 2) with automatic scroll-pause, and refactored `AppsScreen`'s sliding category rail from per-frame width relayout to GPU-only `graphicsLayer` translation + alpha.

## [v0.1.0-alpha.84] - 2027-01-01

### Added
- **7-Step Console-OS Onboarding Wizard & Dual/Single-Screen Mode Selector:** Rebuilt first-run setup into a full-screen, controller-and-touch 7-step wizard (`OnboardingModels`, `ConsoleOnboardingWizardOverlay`) covering **Controls**, **Display** (explicit **Dual-Screen Mode**, **Single-Screen Mode**, **Auto-Detect Displays**, and optional **Swap Primary & Companion Displays**), **Access** (permissions checklist + 1-press Shizuku auto-grant), **Theme** (live OLED/Dark/Light polarity, animated backdrop, motion mode & UI sound pack previews), **Library** (primary/SD ROM folder pickers + instant scan), **Media** (console/game views, 3D/2D box art preference, LaunchBox video preview toggle & auto-scrape on finish), and **Launch** (inline RomM Cloud & RetroAchievements login overlays reusing verify-before-save error handling). Dual-Screen hardware renders a synchronized `CompanionOnboardingShowcase` on Screen 2, and the wizard is replayable anytime from **Settings → System → Run Onboarding Setup**.
  ![7-Step Console-OS Onboarding Wizard on Step 2 Choose Your Screen Mode showing the 7-segment top progress bar, Dual-Screen vs Single-Screen options, Swap Displays toggle, Companion Screen 2 live preview inset, and controller legend bar](docs/changelog/v0_1_0_alpha_84_console_onboarding_dual_single_mode.webp)
- **LaunchBox Video Preview Scraping, Streaming ES-DE Cache & YouTube Trailer Playback:** Added `videoPreview` (`12/12` media toggle) to `LaunchBoxScraperConfig`, **LaunchBox Options**, and the **Artwork Scrape Queue** modal, plus a selectable `VIDEO_PREVIEW` slot in `LaunchBoxGameMediaPickerModal`. Upgraded `LaunchBoxCatalogIndexer` to schema `v2` (`<VideoURL>`, `<ThemeVideoURL>`, `<GameVideo>`), added chunked `48 MB` `videos/<stem>.<ext>` streaming cache support in `ArtworkDiskCache`, added sandboxed `CompanionYouTubeEmbedPlayer` (`youtube-nocookie.com`) fallback for LaunchBox trailer URLs alongside local ES-DE video playback, and hydrated updated video previews live across Single- and Dual-Screen detail views.

### Changed
- **Warmer Console-Accent Stage Lighting & Distance-Graded Studio Floor Reflections:** Replaced overly white focused glare with warmer console-accent-tinted spotlight, sheen, and rim lighting (`computeStageLightTint`), lifted focused hero mirror reflections to `0.70f`, and graded flanking reflections cleanly downward with distance (`ReflectionTier` power-curve falloff) across both Carousels and `ConsoleCoverFlowDeck`.
- **Expanded Low-Padding Second Screen Metadata Showcase:** Tightened outer and card framing padding across `CompanionBrowsingSurface`, `ConsoleDetailsCard`, and `CompanionGameShowcase`, yielding taller **`96–176dp`** 4-across / **`62–98dp`** 2×2 Essential Game cards and a wider 2-column Showcase + Collector's Briefing split.
  ![Split showcase featuring the lowered 50-degree inward-tilted 3D console carousel under warm console-accent stage spotlighting with 70% distance-graded mirror floor reflections alongside the expanded Screen 2 Game Showcase playing a LaunchBox Video Preview with AGSL GPU Shader badge](docs/changelog/v0_1_0_alpha_84_warm_lighting_reflections_video_gpu.webp)

### Performance
- **CPU-to-GPU AGSL Shader Offload & Stress Test Pipeline Telemetry:** Added `BackdropGpuShaders` (API 33+ `RuntimeShader` GPU offload for `DUAL_SPOTLIGHTS`, `OBSIDIAN_MIST`, `LIQUID_MESH`, and `AURORA_CURTAINS` with clean Canvas fallbacks), accelerated `ConsoleHardware3DRelief` with a `2×` downsampled Sobel fast path, disk-persisted relief WebPs, and `Dispatchers.Default` prewarming, and surfaced live `PipelineOffloadSnapshot` / `PipelineOffloadCard` metrics inside the 45s Resource & Stress Scorecard.

## [v0.1.0-alpha.83] - 2027-01-01

### Performance
- **Flagship AUTO Backdrop Pacing & Decode Cap:** Lowered `DeviceHardwareTier.HIGH_END` `AUTO` backdrop cap from `60` → `30` FPS (explicit `ULTRA_60FPS` still runs at `60` FPS) and `coilDecodeParallelism` from `3` → `2` in `DeviceOptimizationProfile` to eliminate idle dual-display 60 FPS burn and multi-core decode spikes on game-list entry.
- **Secondary-Display FPS Cap & `FLOATING_CONTROLLERS` Delay Loop:** Added optional `maxFpsOverride: Int? = null` to `AtmosphericBackdrop` / `AnimatedBackgroundLayer`, capped both Screen 2 backdrops to `20` FPS, and routed `FLOATING_CONTROLLERS` through `delay(...)` when `effectiveTargetFps <= 30` instead of 60 Hz `withFrameNanos`.
- **Single-Radius Live Blur & Screen 2 Scorecard Pause:** Replaced animated `animateDpAsState` live blur ramps in `PrimaryLauncherSurface` and `CompanionScreen` with a fixed `8.dp` / `0.dp` radius to prevent `COMMAND_ISSUE_DURATION` hitches, and wired `LocalBackdropForcePaused` into `BoundCompanionSurface` while the stress scorecard modal is open.
- **Carousel AGSL, Shadow & Unmount Trim:** Gated `CardSurfaceLightingRenderer`'s AGSL shader dispatch to cards with active spotlight/sheen (`±2..±4` wings use the zero-allocation gradient path), skipped negligible horizontal wing shadows, tightened `AgslStageSpotlightBackend.draw` bounds, gated `rememberFocusSweepPhase` to `COVER_STRIP` only, and shortened the entering-games folder exit transition (`135/170ms` → `95/110ms`).

### Fixed
- **Idle/Frame-Paced Effective FPS Accounting:** Added `winMissedVsyncs` tracking and pure-Kotlin `PerformanceTelemetryRecorder.computeEffectiveFps(...)` so idle or frame-paced windows with zero missed vsyncs report smooth effective FPS rather than raw submitted frame counts (`2.0 FPS`), with unit test coverage in `FullAppStressTestLogicTest`.

## [v0.1.0-alpha.82] - 2027-01-01

### Performance
- **Async Cached Haptic IPC:** Cached `hasVibrator()` and `areAllPrimitivesSupported(...)` lookups in `HapticFeedbackController` and dispatched all `vibrate(...)` Binder calls off the main thread onto a shared daemon single-thread executor with latest-wins coalescing.
- **Game Lists Recomposition & Decode Bounds:** Deferred `phaseState.value` reads inside `rememberFocusSweepPhase` to eliminate 60 FPS focus-sweep recompositions, hoisted `GameListThumbShape6`, remembered bounded `ImageRequest`s for `ART_BANNERS` (`480×128`, RGB_565) and row thumbnails (`160×200`) in `GameListRowItem`, and bounded `GameMetadataPane` artwork decodes to `640×640` (`crossfade(false)`).
- **Preset-Bound Clear Logos & Streaming `AlphaTrimTransformation`:** Mapped `GameClearLogoPreset` in `NormalizedGameClearLogo` to tighter decode sizes (`720×270`, `576×216`, `512×200`, `320×128`) with `.allowHardware(false)`, and rewrote `AlphaTrimTransformation.transform()` to stream a single-row `IntArray(w)` buffer instead of allocating a full `IntArray(w * h)`.
- **Debounced Screen 2 Showcase & Bounded Media Decodes:** Added adaptive rapid-scroll debouncing in `CompanionGameShowcasePane` (0ms on single steps `>= 160ms`, `110ms` settle on rapid bursts), hoisted `CompanionFrameShape14` / `CompanionBoxCardShape8`, and bounded Screen 2 poster (`720×440`, RGB_565) and box-art (`384×512`) requests without crossfade.
- **Idle Stress HUD & Ticker Cleanup:** Replaced `StressLivePulseDot`'s 60 FPS `rememberInfiniteTransition` with a `650ms` `LaunchedEffect` toggle, hoisted `StressHoldBadgeShape` / `StressMetricChipShape`, removed `String.format` from the Hold-B countdown, and doubled `hudTickerJob` interval from `250ms` to `500ms`.
- **20 FPS `DUAL_SPOTLIGHTS`, Occluded Backdrop Pausing & Carousel GPU Trim:** Added `LocalBackdropForcePaused` (wired to the open Stress Test Scorecard Modal via `distinctUntilChanged` without recomposing `PrimaryLauncherSurface`), paused the primary backdrop under the single-screen App Drawer, enforced a `50ms` (20 FPS) floor on `DUAL_SPOTLIGHTS`, bounded `AgslStageSpotlightBackend.draw`'s `drawRect` to the active spotlight cone/pool, and tightened Carousel offscreen reflection cutoff from `2.6f` to `1.85f`.

## [v0.1.0-alpha.81] - 2027-01-01

### Performance
- **Single-Decode 3D Console Relief Layers (Carousel & Grid):** Replaced 4× duplicate `AsyncImage` composables per console card in `ReelCarousel` (`ConsoleReliefPainterBox`) and `InterchangeableLibraryRenderer` (`GridHardwareReliefLayers`) with a single `rememberAsyncImagePainter` drawn across shadow, depth rim, specular rim, and foreground passes in `drawBehind` (skipping specular when `<= 0.01f`). Added `.allowHardware(false)` on console requests, tightened console decode bounds to `384–576 × 288–448` (`448×384` in Grid), and narrowed offscreen reflection cutoffs from `4.5f` to `2.6f`.
- **In-Place 3D Relief Bitmap Transform:** Reduced `ConsoleHardware3DReliefTransformation.transform()` from 6 full-image arrays to 3 (`IntArray`, `ByteArray`, `FloatArray`), switched to integer chamfer bevel scanning, shaded Sobel normals in-place into `pixels[]`, and reused mutable `ARGB_8888` input bitmaps.
- **Debounced Prewarm & Cleaner Cold Boot:** Added `settleDelayMs = 220L` (`240L` in Carousel) and `skipInnerRadius = 4` to `ArtworkPrefetchCoordinator.prewarmCarouselWindow` with `radius = 6`, and removed the mismatched untransformed `512×384` console WebP prewarm loop from `AppContainer.prewarmColdBootAsync()`.
- **Isolated 60 FPS Pulse Recompositions & Formatting:** Isolated pulsing dots in `FullAppStressTestOverlays` (`StressLivePulseDot`) and `LeftPagesMenuOverlay` (`LeftBladeActivityPulseDot`) so alpha animation stays in `graphicsLayer`, deferred `TopEdgeDownloadLightBar`'s `indeterminateShiftState` read to `Canvas` draw phase, and replaced `String.format` calls in `FullAppStressScoring.formatCountdown` and the live GPU chip with allocation-free formatting.
- **Shared AGSL `RuntimeShader` Cache:** Introduced `SharedAgslShaders` in `CardSurfaceLighting` so `AgslCardLightingBackend` and `AgslStageSpotlightBackend` reuse lazily compiled shaders and paints across all cards and focus changes, with clean gradient fallback when unavailable.
- **Throttled `DUAL_SPOTLIGHTS` & Quantized Dual-Display Blur:** Routed `effectiveTargetFps <= 30` (including `DUAL_SPOTLIGHTS`) through `delay(sleepMs)` in `AtmosphericBackdrop` instead of `withFrameNanos`, capped/quantized live blurs to `12.dp` (Primary) and `10.dp` (Companion) in `2.dp` steps, and paused occluded backdrops while twin blades, search overlay, or the left pages menu are open.
- **Apps Screen Allocation Cleanup:** Hoisted static `RoundedCornerShape`s and banner scrim brush in `AppShortcutCard`, remembered per-card accent gradient brushes, deferred `rightPaneAlphaState`/`railEdgeFocusState`/`highlightAlphaState` reads to draw/`graphicsLayer` phases in `AppsScreen`, and reused the category highlight brush via `drawBehind`.
- **Tuned Coil Limits & Telemetry Overhead:** Lowered `DeviceOptimizationProfile` Coil memory cache (`0.15 / 0.14 / 0.12`) and decode parallelism (`3 / 2 / 2`), added a `4s` cooldown and main-thread fast path to `DeveloperTelemetryHub.captureActiveAppThreadStacks`, disabled duplicate report writes inside `AppContainer.simulateLowMemoryTrim()`, and relaxed stress test polling cadence from `700ms` (every 4th tick) to `850ms` (every 5th tick).

## [v0.1.0-alpha.80] - 2027-01-01

### Changed
- **Seamless `~14dp` 3D Console Blocks & Embossed 3D Hardware Relief (Carousel & Grid):** Added `ConsoleHardware3DReliefMath` (`cos(tilt)`-compensated tangent-bridged `~14dp` extruded rounded 3D console slabs + cylindrical side contour + `1.2dp` front bevel rim) and `ConsoleHardware3DReliefTransformation` (Coil Sobel normal-shading over 3px edge bevels + luminance detail) paired with a 4-layer draw-phase spotlight-reactive relief stack across both 3D Carousel and Grid View (`ConsoleTileCard` 3D bottom lip `3.6dp` focused / `1.8dp` unfocused), with `ArtworkPrefetchCoordinator` prewarming matching RAM cache keys.
- **Lowered Horizontal Carousels, Dead-Centered Top Logos & `50°` Inward Tilt:** Lowered both Console and Games horizontal carousels to `0.085f` (`REFLECTION_HEIGHT_FRACTION = 0.20f`, Games `hFrac = 0.56f` with top logo), dead-centered the top logo horizontally and vertically inside `solveTopLogoBandHeightDp` between screen top and focused card top, and increased inward amphitheater tilt by `+10°` (`40° -> 50°`) across Horizontal and Vertical carousels (`MAX_TILT_DEG = 50f`, `MAX_TILT_REFERENCE_DEG = 50f`).
- **Title-Free Dual-Screen Screen 2 Console Showcase:** Removed the top console/folder title text completely on Screen 2 (`hideLogoHeader = true`, `logoSlotHeightDp = 0f`) so Screen 2 opens cleanly with metadata, synopsis, and taller 4 Essential Game cards (`88–156dp` 4-across / `56–88dp` 2×2) while keeping Single-Screen 50/50 split unchanged.
  ![Lowered 50-degree inward-tilted 3D console carousel with dead-centered top logo, seamless 14dp extruded console blocks, embossed clean-wire console hardware, and title-free Screen 2 showcase with 4 Essential Game cards](docs/changelog/v0_1_0_alpha_80_3d_console_relief_carousel_screen2.webp)

### Fixed
- **Smooth Interruption-Safe Top Logo Crossfade (Zero Flash / Scan Line):** Replaced `TopToBottomCurtainLogoTransition` (`BlendMode.DstIn` gradient wipe) with pure opacity `SmoothLogoCrossfadeTransition` + `LogoCrossfadeMath` (`220ms` exit / `300ms` enter) that continues from live opacity on rapid scrolling with zero wipe line or flash, and gated `NormalizedGameClearLogo` rendering on `AsyncImagePainter.State.Success`.
- **Cleaned White Wire/Strap Fills & Edge Halos Across All 55 Console Icons:** Removed trapped studio-white fills inside controller cables, wrist straps, and cord loops (`saturn`, `genesis`, `atari5200`, `3do`, `wii`, `scummvm`, `dos`, `intellivision`, `colecovision`) and ran 2-pass white-matte dark-wire/edge defringing across all 55 bundled `console_art_*.webp` assets while preserving genuine white hardware shells.

## [v0.1.0-alpha.79] - 2027-01-01

### Added
- **Top Console Logo & Logo-Free Screen 2 Showcase (Dual-Screen):** Moved the Console Logo off the secondary display to sit prominently above the horizontal Dual-Screen Console Carousel while keeping Console Logos in Single-Screen 50/50 split mode. Screen 2 (`hideLogoHeader = true`) now devotes its full height to a bold title, crisp metadata, expanded synopsis, and **4 larger Essential Game cards** (`FOUR_ACROSS` ≥ `560dp`, `GRID_2X2` ≥ `340dp`, else `STACKED`).
- **55-Console Classics Expansion & Rotating 4 Essentials:** Expanded `BuiltInConsoleCatalog` so every single one of the **55 built-in console IDs** ships with **10+ curated classics**. `ConsoleEssentialRotationTracker` blends up to 4 owned high-rated titles (`metacriticScore >= 82` or `rating >= 4.0f`) and rotates 4 fresh picks per console visit without back-to-back repeats.
- **2-Second Idle Muted Video Previews:** Added `IdleGameVideoPreviewLayer` across Dual-Screen Screen 2 and Single-Screen preview panes (`GameLeftPreviewPane`, `GameMetadataPane`) with a **`2,000ms`** idle settle delay, muted looping playback, and tap-to-unmute support, backed by local ES-DE `videos/<stem>.{mp4,webm,m4v,mkv}` discovery in `ArtworkDiskCache` and `SafRomScanner`.
  ![Logo-free Dual-Screen Console Details with 4 Essential Game cards alongside a 2s idle muted video preview and a split login card showing an inline red error banner and highlighted failing field](docs/changelog/v0_1_0_alpha_79_screen2_essentials_video_login.webp)
- **Dev Mode "Show All Consoles (Testing)" Toggle:** Added a testing toggle in both **Settings → Developer** and **Quick Settings** (visible strictly while Developer Mode is unlocked, and auto-resetting to `false` when locked/hidden) to reveal all 55 built-in console folders for inspecting hardware art and logos.

### Changed
- **Unified 9-Card `40°` Carousel, Padded `4:3` Console Cards & Curtain Logo Dissolve:** Unified both Console and Games Carousels to **9 visible cards** (`4` flanks per side, `±5..±6` off-screen buffers, cutoff `6.45f`), steeper **`40°`** inward amphitheater tilt, stronger focused-card pop (`Z_STEP_FIRST_RATIO = 2.15f`), slightly lifted horizontal track (`0.035f`), enlarged shifted-down top logos (`CAROUSEL_TOP_HORIZONTAL`: `16,800 dp²`, `48–86dp` H, `420dp` W; `CAROUSEL_TOP_VERTICAL`: `8,200 dp²`, `36–62dp` H, `276dp` W) guarded by `solveTopLogoPlacementDp`, and a slow feathered **top-to-bottom curtain dissolve** (`460ms` exit, `520ms` enter, `70ms` delay, `28%` feather). Framed console + controller art cleanly **inside** padded `4:3` rounded slabs in Carousel and `10dp`-padded `ConsoleTileCard`s in Grid (`1.03×` lift), and eliminated the unfocused double-3D-box artifact with a single crisp thin (`<= 5.2dp`) seamless solid edge rim.
  ![Unified 9-card 40-degree inward-tilted Console and Games Carousels featuring padded 4:3 console cards with thin edge rims, enlarged top logos, and glossy mirrored floor reflections](docs/changelog/v0_1_0_alpha_79_unified_carousel_padded_console_cards.webp)
- **Frosted-Glass Curved Side Blades (Light, Dark & OLED):** Redesigned the Left Pages Blade into a full-height **`34%`** concave frosted-glass blade (`30dp` bow, `256dp` min width) with a flush far-left `4dp` accent indicator bar, soft translucent row wash, and hairline dividers. Redesigned all right-side drawers (`Quick Settings`, `Console Actions`, `RomM Game Actions`) into floating rounded **`34%`** frosted curved cards (`26dp` left corners, `14dp` bow, `8%` vertical inset) with smooth pill toggle switches (`ConsolePillSwitch`), right-aligned chevron value steppers (`ConsoleChevronStepper`), and inline focused descriptions.
  ![Split Light and Dark theme preview of the frosted-glass concave left Pages blade and floating rounded curved right Quick Settings blade with pill switches and chevron steppers](docs/changelog/v0_1_0_alpha_79_frosted_curved_side_blades.webp)

### Fixed
- **RomM & RetroAchievements Verify-Before-Save Login UX:** Added pure-Kotlin `ServiceLoginErrorClassifier` and live credential verification across all 4 login pages before writing DataStore or closing dialogs. Failures keep the user on the login screen with client credential rollback, a prominent red `ErrorOutline` banner, red field highlights that clear on edit, auto-focus to the failing field, `"Verifying..."` busy state, and boundary haptic feedback.
- **Dual-Screen Wake Flash & Controller Focus Recovery:** Added `DualScreenWakeHoldPolicy` (`1,800ms` wake grace hold, ignores sleeping display states, waits for `STATE_ON` before launching `CompanionActivity`), `CompanionFocusabilityPolicy` (dynamic `FLAG_NOT_FOCUSABLE` + `companionWindowFocused`), and hardened `WakeFocusRecoveryPolicy` (`[120, 350, 750, 1350, 2200]` ms checks, `ACTION_SCREEN_OFF` receiver, `InputDeviceListener`, root content child focus fallback, `FLAG_ACTIVITY_NEW_TASK` reclaim, and recent-wake-gated focus-loss recovery).

### Performance
- **Carousel Render-Path & Image Pipeline Optimization:** Replaced per-frame `Modifier.layout` z-sorting with `visualCenterIndex`-keyed `Modifier.zIndex`, eliminated triple-layer offscreen `SrcAtop` hardware rendering for single-pass clipped lighting, skipped offscreen layer/reflection passes past `|offset| >= 4.5f || alpha < 0.05f`, cached `DualSpotlightTrajectory` once per frame at stage level with 1-entry per-slot shadow reuse, isolated `CarouselTopLogoOverlay` and 3D box inspection state, aligned quantized `±8` carousel prewarming and `960×340` console logo prewarming, sped up `AlphaTrimTransformation`, and tuned Coil RAM cache (`0.24/0.20/0.14`) and parallelism (`6/4/2`).
- **Accelerated Cold Bootup:** Added lazy DI initialization in `AppContainer`, `ColdBootDeferralGate` deferring secondary ViewModels and `settingsViewModel.effects` until the first committed `Choreographer` frame, `bg_launch_splash.xml` launch splash drawable, tightened `BootRevealTiming` (`240ms` hold + `180ms` fade), and asynchronous `prewarmColdBootAsync()` outside `ArcDsApp.onCreate()`.

## [v0.1.0-alpha.78] - 2027-01-01

### Changed
- **Console Hardware + Controller Pop-Out Cards (Carousel, Grid, List & Cylinder):** Upgraded console cards across all 55 built-in systems with real-world 3/4 studio console + controller photography (Evan Amos / Vanamo Online Game Museum via Wikimedia Commons, plus existing studio assets for Arcade, Pokémon Mini, Switch 2, MSX, and PICO-8, and matching studio renders for Windows and ScummVM), tightly trimmed as defringed RGBA WebPs with `allowRgb565(false)`.
  ![Tall borderless dark-tinted 3D console slabs with inward tilt, photorealistic console + controller hardware breaking dramatically past the left and right edges, overhead stage spotlight, and glossy mirrored floor reflections](docs/changelog/v0_1_0_alpha_78_console_hardware_popout_cards.webp)
  - **Carousel:** Switched console pedestals to a taller **`0.90:1`** aspect while keeping existing borderless solid dark-tinted console-color 3D slabs, zero-grey spotlight lighting, and glossy floor reflections. Hardware + controller artwork now overflows cleanly past the slab edges (`1.44×` wide horizontal / `1.24×` vertical; modest `1.06×` on square folder icons), drops the white sticker bevel in favor of a soft grounded cast shadow and contact ellipse, uses offscreen `BlendMode.SrcAtop` so stage dimming and spotlight wash affect only opaque hardware pixels, decodes at `760×560`, and reflects overhanging hardware in the mirrored floor strip.
  - **Grid, List & Cylinder List:** Added grounded cast drop shadows, tighter `4dp` padding, and a subtle `1.04×` inner pop lift inside `ConsoleTileCard`; widened `ConsoleListRowItem` thumbnails to `1.32:1`; and added `74dp`-wide hardware thumbnails (with matching trailing optical-centering spacer) for console/folder rows in `CylinderGameList`.
  - **Credits:** Credited **Evan Amos — Vanamo Online Game Museum** (Wikimedia Commons, Public Domain / CC0 / CC BY-SA) across `ConsoleBundledArtwork`, `ArtworkCreditsDialog`, and the `About ArcDS` modal.
- **45s Full-App & Resource Stress Test (CPU, GPU, VRAM & RAM):** Shortened the automated stress test from 2 minutes (`120s`) to a focused **45 seconds** across all 10 phases, tightened sampling to `700ms` (with live mid-phase PSS/VRAM/Native refreshes), and expanded phase grading, live HUD chips, run-to-run deltas, and `/ArcDS/logs/` exports to track **CPU** (`avg`/`peak` 1-core %, total capacity %, threads), **GPU** (`avg`/`peak` frame time ms, `%` of refresh budget, VRAM MB), and **RAM** (PSS baseline/peak/final, Java heap %, Native heap, Coil cache). Added 3 side-by-side **CPU / GPU / RAM Resource Profile Cards** (`OK`/`HIGH`/`OVER` badges + hotspot phase) and **Optimization Findings** to the scorecard modal, and fixed D-Pad scrolling across the full list.
  ![Flat dark OLED UI showcase showing the reversed inward concave cyan-rimmed Left Pages Blade on the left and the 45s Resource & Stress Scorecard with CPU, GPU, and RAM profile cards on the right](docs/changelog/v0_1_0_alpha_78_stress_resource_profiler_left_blade.webp)
- **Reversed Left Blade Menu Curve:** Reversed `LeftCurvedGuideBladeShape` and `drawLeftGuideBladeRim` so the Left Pages Blade's right edge curves smoothly **inward** (concave arc bounded strictly inside `(width - bow)..width`) while leaving every right-side blade menu (`Quick Settings`, `Console Actions`, `RomM Game Actions`) completely unchanged.
- **Zoomed-Out 11-Card Console Carousel (`5` Flanks Per Side):** Pulled the Console Carousel hero framing out (`50%` height horizontal / `62%` width vertical) with a smoother **`~1.45×`** focus-to-flank scale step, expanded visible slots from `9` to **`11`** (`-5..+5`, plus off-screen buffers `±6..±7` for zero pop-in), packed Wing 5 cleanly to the screen edges across both orientations, and stretched the zero-grey distance shadow falloff smoothly across all 5 flanks (`0% -> 26% -> 48% -> 88%`). Kept the Games Carousel at `9` cards (`4` per side) so 3D retail boxes stay bold and detailed.
  ![Flat dark OLED UI showcase featuring the zoomed-out 11-card Console Carousel with 5 inward-tilted hardware+controller cards per side above the balanced Games 3D Box Carousel with a unified medium-bold game logo positioned cleanly above the lifted box](docs/changelog/v0_1_0_alpha_78_11card_console_carousel_unified_logos.webp)
- **Games View Vertical Framing & Unified Equal-Area Game Clear Logos:** Lifted the horizontal Games Carousel closer to center (`10% -> 5.5%` below center) and dropped the top Clear Logo slightly down (`10dp -> 24dp` horizontal / `16dp` vertical) for tighter logo-to-box pairing with zero reflection clipping. Added shared `GameClearLogoSizing`, `GameLogoAspectCache`, and `NormalizedGameClearLogo` (powered by `AlphaTrimTransformation` + synchronous intrinsic sizing) so square crests, standard wordmarks, and ultra-wide banners render at one consistent optical weight across Games Carousel (`74dp` cap), Companion Screen 2 (`50dp`), Single-Screen Split & Metadata headers (`44dp`), Tile Overlays (`28dp`), and Compact HUDs (`26dp`).

## [v0.1.0-alpha.77] - 2027-01-01

### Added
- **3D Game Box Close-Up Zoom (`LT`/`RT`):** Added continuous analog and digital `LT`/`RT` trigger zoom capture inside the Games 3D Carousel (`TriggerZoomVector`), zooming the focused physical retail box smoothly between **`1.0×` and `2.0×`** even before rotating. Zooming lifts the box toward screen center, gently fades the top Clear Logo and dims surrounding cards for sharp rear-cover/spine reading, upgrades software texture decodes to `1024×1024` (spine `256×1024`), auto-fades the `R-Stick Rotate • LT/RT Zoom • R3 / B Reset` hint pill after `2.5s`, and lets **`B`**, **`R3`**, or switching games reset zoom and angle cleanly before `B` exits back to Consoles.
  ![Lowered borderless inward-tilted amphitheater 3D carousel with enlarged top game logo, 2x center-to-flank scale, zero-grey real-life spotlight falloff with inner-edge spill, and zoomed rotated 3D box preview](docs/changelog/v0_1_0_alpha_77_inward_carousel_lighting_zoom.webp)

### Changed
- **Inward Amphitheater Carousel, `~2×` Focus Contrast & Lowered Stage:** Flipped carousel wing tilt inward (`±32°`) facing the center hero card across both Horizontal Dual-Screen and Vertical Single-Screen carousels. Increased center hero sizing (`~58–63%` height horizontal, `~78%` width vertical) while shrinking flanking cards to `~52%` at `±1` (`~38%` at `±4`), shifted both Console and Game horizontal carousels closer to the bottom edge with a tighter, subtler Fresnel reflection (`24%` height, `0.42` top alpha), and enlarged the top Game Clear Logo up to **`104dp × 520dp`** (`72dp × 300dp` vertical split) with a bolder fallback title.
- **Zero-Grey Real-Life Distance Lighting & Borderless Cards:** Removed all carousel card outlines, focused accent cursor borders, bevel rims, slab edge strokes, and 3D box outer white wireframes so size, inward framing, lighting, and shadows define focus cleanly. Eliminated the `50%` wing desaturation (`DESATURATION_MAX = 0f`), gated specular sheen strictly under the spotlight, attenuated overlay light inside shadows to kill muddy grey fog, flipped wing crease shading so outer edges darken into pure-black shadow (`0% -> 30% -> 58% -> 88%`) while immediate `±1` neighbors catch warm inner-edge spotlight spill.
- **Weighted Bouncy Glide & Slow Theatrical Spotlight Bloom:** Slowed the carousel spring from `stiffness = 380 / damping = 0.68` to **`stiffness = 195 / damping = 0.62`** (~`380–450ms` silky glide with gentle overshoot settle; rapid D-pad presses still retarget instantly). Dim-out remains snappy (`135ms` Carousel / `90ms` Grid), and once focus settles, the spotlight warms up slowly over **`850ms`** across both Carousel and Grid View.

### Fixed
- **3D Box Rotation Getting Stuck at Detents:** Keyed the inspection frame clock on live stick/trigger activity (`shouldContinueInspectionLoop`) so snapping cleanly to Front (`0°`), Spine (`±90°`), or Back Cover (`180°`) idles without ever locking out subsequent Right-Stick rotation or `LT`/`RT` zoom inputs.
- **Controller Focus Lost After Sleep/Wake (No Screen Swipe Required):** Kept `CompanionActivity` and `CompanionPresentation` permanently non-focusable (`FLAG_NOT_FOCUSABLE`, preserving full Screen 2 touch support while forwarding any stray key/motion events to `MainActivity`), added `ACTION_SCREEN_ON` / `ACTION_USER_PRESENT` + primary `DisplayListener` wake recovery in `MainActivity` with stale-latch clearing, staggered gamepad rescans (`150ms`, `450ms`, `1000ms`), `decorView.requestFocus()`, `hasWindowFocus()`-guarded immersive bar re-hiding, and debounced Display 0 self-focus reclaim via `WakeFocusRecoveryPolicy`.

## [v0.1.0-alpha.76] - 2027-01-01

### Added
- **LaunchBox GamesDB Zero-Key Primary Scraper & Full Media Suite:** Added streaming local indexing of LaunchBox `Metadata.zip` (`<Game>`, `<GameAlternateName>`, `<GameImage>`) into per-console JSONL shards covering all 55 ArcDS console platforms with zero API key required. Added Room DB v13 media fields (`boxBackArtUrl`, `boxFullArtUrl`, `cartDiscArtUrl`, `titleScreenUrl`, `bannerArtUrl`, `launchboxDbId`), automatic `Box - Full` wrap slicing into `[Back | Spine | Front]`, full **LaunchBox & Scraper Options** settings screen (provider priority, region priority, auto-sync, reconstructed/fanart fallbacks, and all 11 media type toggles), and a controller-friendly per-game **Browse LaunchBox Media** picker inside the Game Action Drawer (`Details` tab row 2).
  ![Thick rounded outward-tilted 3D console carousel with tactile popout icons and soft spotlight, rotatable 6-sided physical game box revealing front/spine/back art, 45% sleek gently curved side blade, and zero-cutoff Console Details with horizontal Essential Games mini-cards](docs/changelog/v0_1_0_alpha_76_launchbox_3d_boxes_carousel.webp)
- **Rotatable 6-Sided 3D Physical Game Box (Right Analog Stick Inspection):** Rendered all 6 faces (`Front`, `Back`, `Left Spine`, `Right Opening Edge`, `Top Edge`, `Bottom Edge`) of the focused game box in the 3D Carousel using zero-allocation `Matrix.setPolyToPoly` homographies with exact shared corner vertices (`0.0px` seam gap), backface culling, and Lambert diffuse shading. Spin freely in 360° yaw and pitch with the Right Analog Stick (resting cleanly at magnetic cardinal detents including `180°` Back Cover hands-free), press **`R3`** to snap back to Front, and see procedural retail Back-of-Box fallbacks (console ribbon, screenshot frame, synopsis, spec table, and barcode) when no rear scan is cached.

### Changed
- **45% Sleek Curved Side Pop-Out Blades:** Widened all 4 side pop-out blade menus (`Left Pages Menu`, `Right Quick Settings`, `Console Actions`, `RomM Game Actions`) from `35%` to **`45%`** (`SIDE_BLADE_OPEN_WIDTH_FRACTION = 0.45f`) and straightened the arc from `28dp` to a refined **`15dp`** bow (`SIDE_BLADE_CURVE_BOW_DP = 15.dp`).
- **Thicker Rounded Outward-Tilted 3D Console Carousel & Popout Icons:** Increased console slab thickness (`CONSOLE_SLAB_DEPTH_RATIO = 0.25f`) with smoothed **`18dp`** rounded edges and matching rounded cast shadows, flipped unfocused cards outward into a `32°` convex drum fan, softened stage spotlight & surface falloff while preserving peak brightness, and added 3-layer tactile popout relief (`shadow + specular bevel + tilt parallax`) strictly on hardware Console and Folder cards.
- **Grid View Softer Lighting & `~1.14×` Focus Pop:** Removed harsh white top-rim glare, diagonal glass streaks, and sharp overhead cones in Grid view while preserving `100%` vivid brightness with a soft wide ambient glow + deeper drop shadow. Boosted focused tile pop to **`1.11×–1.15×`** (`dampingRatio = 0.64f`, `stiffness = 460f`, `-2dp` lift) with viewport-scaled clip-safe padding keeping zero cutoff and exact whole rows.
- **Single-Screen Zero-Cutoff Console Metadata:** Added deterministic `ConsoleDetailsViewportBudget` height budgeting across `320dp–720dp` viewports, removed vertical scrolling from `ConsoleDetailsCard`, and redesigned the 3 **Essential Games** into sleek horizontal mini-cards (3-across on wide Screen 2, 3 stacked mini-rows on narrow 50/50 split) with box-art thumbnails on the left and title/year/genre on the right.

## [v0.1.0-alpha.75] - 2027-01-01

### Added
- **Symmetrical 35% Curved Twin Blades (Pages Menu & Action Drawers):** Redesigned the Left Pages Menu (`220ms` single-piece slide, `28dp` convex right arc + neon rim) and every Right-Side Drawer (`Quick Settings`, `Game/App/Console Actions`, `RomM Actions` with `28dp` convex left arc + neon rim) into full-height `35%` translucent glass blades with open hairline-divided rows and synchronized stage blur/dim behind them.
  ![Symmetrical 35% curved twin blades, inverted alabaster Light theme with crisp black console logo and glossy floor reflections, and open box-free Settings](docs/changelog/feature-twin-curved-blades-light-mode-open-settings.webp)
- **Inverted Light Theme Backgrounds & Clean Card Reflections:** Updated Light mode backgrounds to a bright alabaster canvas (`#F2F5F9`) with deep charcoal slate (`#0F172A`) animated highlights, luminance-deepened console ink colors, minimal vignette washout, and boosted procedural renderer alpha. Across Carousel, Grid, and Cylinder List, Light mode now disables unselected darkening, scroll-state dimming, wing desaturation, and spotlights (`0%`), while preserving crisp bottom floor reflections.
- **Auto Theme-Default Console Logos & Smart Thin Contrast Borders:** Added **`ConsoleLogoVariant.AUTO`** (new default with one-time migration) and exposed **Console Logos** under `Settings → Appearance`. `AUTO` picks **White** on OLED, **Colored** on Dark, and **Black** on Light with zero outlines on high-contrast defaults. Low-contrast overrides automatically add a thin high-contrast perimeter contour (`White` or white-ink `Colored` on Light → thin black border; `Black` or dark-ink `Colored` on OLED/Dark → thin white border). Game Clear Logos remain untouched.

### Changed
- **Open, Box-Free UI Unification & Full-Height `14dp` Inner Rails:** Removed stacked card boxes, icon borders, capsule boxes, and the bottom description dock across **Settings**, **Downloads**, **Emulator Profiles**, **Apps**, **Screen Launch Routing**, **RetroAchievements**, **Companion Surfaces**, **Login Pages** (preserving crisp white text over the dark left `40%` artwork panel in all themes), and shared modals (`Quick Sort/Filter`, `Shortcuts Guide`, `Search`, `Artwork Credits`, `Disc Picker`, `Launch Error`, `Shizuku Guide`, `About ArcDS`, `Developer Logs`, `Permissions Setup`, `Save Folders`, `Scraper Queue`, and `Custom Wallpaper`). Settings rows now expand full uncut descriptions inline on focus, and sub-pages wrap labels cleanly with zero truncation.

### Fixed
- **Universal Controller Navigation Across All 7 Overlays & Modals:**
  1. **About ArcDS:** Migrated to `LB`/`RB` underline tabs, `LT`/`RT` & `◄`/`►` release history stepping, `A`/`Y` highlights toggle, and tracked `focusedIndex` scrolling.
  2. **Artwork Credits:** Replaced blind list scrolling with tracked `focusedIndex` + `KeepListItemVisible` and open hairline rows.
  3. **Shizuku Guide:** Theme-aligned open chapter rail and toggle rows with crisp focus indicators.
  4. **Downloads:** Added focusable bulk toolbar (`Pause All`, `Resume All`, `Clear Done`) entered via `▲` from row `0` plus `Y` shortcut.
  5. **Permissions Setup:** Made `Auto-Grant (Shizuku)` D-pad focusable (`▲` from top row) and triggerable via **`Y`** (`[Y]` glyph shown).
  6. **Developer Diagnostics:** Added focusable top toolbar (`▲` from list top), **`L3`** (`Bundle`), and **`R3`** (`Write File`) bindings, underline tabs, and theme-aware stack trace backgrounds.
  7. **Apps Drawer:** Replaced stock Material `OutlinedTextField` with controller-friendly `ConsoleDarkTextField` (`[Y]` glyph).

## [v0.1.0-alpha.74] - 2026-12-31

### Added
- **Studio Theater Spotlight Beam, Lit Floor Pool & High-Contrast Cast Shadows (Carousel, Grid & Cylinder):** Upgraded stage lighting to studio white tinted `25%` with the active console's brand color across both AGSL `RuntimeShader` (Android 13+) and zero-allocation gradient fallbacks (Android 10–12). Boosted the 3D Carousel overhead volumetric cone (`0.14 → 0.36` peak), bright elliptical floor pool (`0.24 → 0.50` peak), hero Fresnel floor reflection (`0.42 → 0.56` top alpha while dimming wing reflections down to `~0.04–0.12`), grazing top-edge shoulder wash + bright specular top rim crest (still zero white dot in the middle of cover art), and all 3 directional cast shadow layers (`contact` up to `0.80`, `penumbra` up to `0.68`, `neighbor occlusion` up to `0.62`, `spine shadow boost` up to `0.38`). Added matching dramatic overhead halo (`0.40`), bright elliptical shelf pool (`0.46`), heavy 2-layer drop shadow (`0.64` / `0.76`), grazing top-crest wash, glass sheen, and crisp rim catchlight to Grid tiles, plus a stop-activated stage spotlight and directional cast shadow behind the enlarged Cylinder List hero row.
  ![Deep theater blackout with studio spotlight cone, bright floor pool, zero-cutoff exact whole-row Grid, and darkened 3D Cylinder List](docs/changelog/feature-theater-blackout-spotlight-exact-grid.webp)
- **Stop-Activated Grid Stage Dimming:** Moving the cursor or scrolling in Grid view now turns off the spotlight (`65ms`) and dims the active/passing tile (`55%` Dark/OLED, `28%` Light), blooming cleanly back on (`220ms`) once cursor movement stops (`130ms` debounce) — matching the Carousel stage experience.

### Changed
- **Deep Unfocused & Scroll-State Darkening Across All Views:** Darkened Carousel unfocused wings from `52% → 82%` up to **`75%` (wing 1) → `92%` (wing 4)** (with `50%` wing desaturation) and passing center while scrolling from `32%` to **`58%`** (wings `84–94%`). Darkened unfocused Grid tiles from `28%` up to **`65%`** (`RGB` brightness scaling on transparent frameless 3D boxes so edges stay crisp). Deepened Cylinder List outer drum rows (`~55%` on `±1` neighbors ramping to **`~90%`**) and added scroll-state dimming (`48%` passing center) that clears to `0%` once settled.

### Removed
- **Removed `XLarge` Density Entirely:** Deleted `XLARGE` from `LibraryDisplayDensity` and all Settings / Quick Settings selectors (Grid densities are now **`Large`**, **`Medium`**, **`Small`**; List densities are **`Large`**, **`Medium`**, **`Cylinder`**). `Large`, `Medium`, and `Small` keep their own proportions, and any previously stored `"XLARGE"` setting falls back cleanly to **`Medium`**.

### Fixed
- **Zero Bottom Cutoff in Grid View (`Large = 2 rows`, `Medium = 3 rows`, `Small = 4 rows`):** Rebuilt `computeExactGridMetrics` as an exact whole-row solver that derives tile sizes from `targetRows` (`2` / `3` / `4` full rows on landscape), auto-fits columns to each console's physical box aspect ratio, distributes remaining slack into balanced horizontal/vertical spacing, and locks `LazyVerticalGrid` strictly to `(lockedWidthDp, lockedHeightDp)` so `0%` of an off-screen row can ever peek or slice at the bottom.

## [v0.1.0-alpha.73] - 2026-12-31

### Added
- **Theater Stage Spotlight 3D Carousel, Sculpted 3D Console Slabs & Fresnel Reflections:** Upgraded console and folder cards in the 3D carousel into sculpted `4:3` 3D slabs with solid brand faces, extruded dark-tinted side/spine walls, metallic accent stripes, specular `1.2dp` bevel seams, and a resting `2.5dp` grounded bottom lip. Reduced unfocused carousel wings from `9` to **`4` per side** (`9` visible cards total + `2` off-screen buffers `±5..±6`) spaced wider to stay flush edge-to-edge across Dual-Screen and Single-Screen viewports. Added full theater stage dimming while scrolling (`~32%` passing center, deepened wings) that lifts strictly the focused hero card to `0%` dim when stopped, blooming on a soft feathered volumetric overhead beam and elliptical floor pool (AGSL `RuntimeShader` on Android 13+, zero-allocation gradient fallback on Android 10–12) while cutting the face hotspot down to a subtle grazing top-edge catchlight (`6.5%` Dark/OLED, `4.5%` Light). Added a tight grounding contact shadow seam and exponential Fresnel floor reflection beneath horizontal boxes that glows brightest under the lit hero card.
- **Top Game Clear Logo Header & Bottom Title Removal:** Removed the bottom console/game caption from the 3D carousel and added a centered scraped **Clear Logo** header (`AlphaTrimTransformation`, stylized display-font title fallback only when missing) pinned above the focused box in Game Carousel views, suppressing `IdleGameSpotlightHud` during `CAROUSEL_3D` game browsing to prevent overlap.
- **Curated Top 3 Best Games per Console (`55` Systems):** Removed the `"Emulator: ..."` label from console metadata and added an **ESSENTIAL GAMES** 3-column showcase row below each real console's bio (never shown on folders) across all `55` built-in consoles. Automatically matches owned ROMs (normalizing region/dump tags), upgrades slots with scraped box art (respecting `3D Box Preferred`), and enables quick-launch taps on both Screen 2 and Single-Screen split panes.
- **Full Grid Stage Spotlight Lighting, Reflections & Distinct Zero-Dead-Space Densities:** Added strictly distinct column counts across **`XLarge`**, **`Large`**, **`Medium`**, and **`Small`** (preventing `XLarge` width from collapsing down to `Large`), trimmed outer margins to `4dp`, and expanded `LazyVerticalGrid` containers to fill `100%` of the viewport width and height. Added theater stage treatment to both Console and Game Grids: gently dimmed unfocused tiles (`28%` Dark/OLED, `14%` Light; RGB-matrix dimming on transparent frameless 3D boxes), smooth cursor-gliding overhead spotlight halos and lit shelf pools, 2-layer cast drop shadows deepening at rest, diagonal glass sheen with top rim catchlights on framed cards, and a conditional `10dp` mirrored glossy shelf reflection strip rendered strictly beneath the focused tile (disposed when unfocused).
  ![Theater stage spotlight 3D carousel with sculpted console slabs, zero-dead-space spotlighted Grid, and enlarged 1.34x Cylinder List hero row](docs/changelog/feature-stage-spotlight-grid-cylinder.webp)

### Changed
- **Enlarged Cylinder List Hero Row (`1.34×` / `+56dp` Z):** Boosted `CylinderGameList` focused row scale from `1.09×` to **`1.34×`**, Z-lift from `+36dp` to **`+56dp`**, shadow elevation to `32dp`, and refined row widths (`68%` full-screen / `72%` compact split) with gentle vertical parting on `±1` neighbor rows and deeper unfocused contrast so the hero row commands focus without overlapping titles.
- **Smaller Corner-Only Bottom Button Glyphs:** Scaled `ConsoleFloatingPromptBar` glyphs to **`0.82×`** and replaced the full-width bottom dark gradient bar with localized feathered radial gradients strictly behind active bottom-left and bottom-right glyph clusters (`100%` clear middle).
- **Faster Continuous Background Dual Spotlights:** Accelerated `DualSpotlightTrajectory` nearly `3×` (`28s → 10s` cycle) across wider separated orbital paths and exempted `DUAL_SPOTLIGHTS` from the `15s` idle rest pause so ambient spotlights keep flowing gently while browsing (still honoring `Static`, `Reduce Motion`, and `Battery Saver`).

## [v0.1.0-alpha.72] - 2026-12-31

### Added
- **New Default `Dual Spotlights` Animated Background (Screen 1 & Screen 2):** Added **Dual Spotlights** as the new default background style across `OLED`, `Dark`, and `Light` (one-time migration from `Soft Mist` / `Theme Default`, with every other background still selectable in **Animated** or `0 FPS` **Static** mode). Renders two soft, dim, slow-drifting round pools of light synced via `SystemClock.uptimeMillis()` on a clean canvas (suppressing extra static washes and corner blooms) that automatically match the focused console's palette (including games inside `All Games`, `Recent`, `Favourites`, and `Collections`) or fall back to ArcDS's signature **Electric Cyan** (`#38BDF8` / `#06B6D4`) on folder cards, `Settings`, `Downloads`, `Achievements`, and empty views. Always visible on **Screen 2** while browsing (even behind the game dossier, keeping low-glare dark during active gameplay) and on **Screen 1** everywhere except Single-Screen Game Library (which keeps full-bleed game art).
- **Stop-Activated Focused Card Overhead Spotlight & 3-Layer Light-Steered Directional Shadows:** Updated the 3D carousel lighting so the overhead spotlight illuminates strictly the centered focused card (plus its subtle top rim crest and single-pass mirrored floor reflection) when at rest — fading swiftly off (`~80ms`) as soon as you drag or spin and blooming smoothly back on (`~250ms`) once settled. Added 3-layer directional shadows steered downward and outward away from the center spotlight plus a subtle live lean away from the drifting background **Dual Spotlights**: (1) tight contact + diffused cast floor/drop penumbra shadows on every console and physical game box card, (2) card-on-card overlap occlusion cast onto tucked neighbor edges/faces, and (3) directional face & extruded spine/edge self-shadowing on receding angled surfaces (soft ambient depth persists while spinning and deepens at rest). Works via the existing single-pass AGSL `RuntimeShader` (Android 13+) and zero-allocation gradient fallback (Android 10–12).
  ![Dual Spotlights background, stop-activated hero spotlight, 3-layer directional shadows, and 19-card edge-to-edge 3D carousel](docs/changelog/feature-dual-spotlights-edge-carousel.webp)

### Changed
- **True Edge-to-Edge 19-Card 3D Carousel (9 Wings per Side, Zero Clipping or Pop-In):** Expanded Cover Flow wings from `5` to **`9` visible wing cards per side** (`-9..+9`, `19` visible slots) plus **`2` hidden off-screen buffer cards per side** (`±10..±11`, `VISIBLE_CUTOFF = 11.45f`) while keeping small lists strictly deduplicated. Removed the outer `10%` transparent `DstIn` edge-chop mask and `CompositingStrategy.Offscreen` pass, stripped outer padding and horizontal cutout insets around the Games Carousel (keeping metadata panes neatly padded) so both Consoles and Games bleed solid flush to the screen edges in Dual-Screen and Single-Screen 50/50 split modes, packed wings smoothly down to `~52%` scale at wing `9`, and softened wing darkening (`0.36 → 0.80`) so box art and brand hues stay vivid right up to the bezel.

## [v0.1.0-alpha.71] - 2026-12-31

### Added
- **Realistic AGSL & Gradient 3D Card Surface Lighting (Spotlight, Specular Sheen & Rim Catchlights):** Added scroll-synced radial spotlights directly across focused card faces, angle-responsive directional specular sheen ribbons, crisp matte inner bevels with exposed-edge rim highlights, and capped natural ambient crease shading (`≤ 34%`) across 3D Cover Flow console cards, 1:1 physical retail game boxes, and 3D Cylinder List rows — powered by a single-pass GPU `RuntimeShader` (AGSL on Android 13+) with zero-allocation unit-space gradient fallbacks on Android 10–12 across `OLED`, `Dark`, and `Light` themes.
  ![Realistic 3D card spotlight, specular sheen, rim catchlights, and single-pass floor reflections](docs/changelog/feature-carousel-lighting-renderthread.webp)

### Changed
- **RenderThread-Locked Zero-Recomposition 3D Carousels & Single-Pass Floor Reflections:** Moved all per-frame 3D carousel and cylinder transforms (`rotationX`/`rotationY`, `translationX`/`translationY`, `scale`, `alpha`, `cameraDistance`, continuous `zIndex`, physical retail box spine/edge extrusion, and surface lighting) into deferred `Modifier.layout`, `Modifier.graphicsLayer`, and `drawWithCache` / `drawBehind` phases with integer-midpoint window tracking so scrolling runs with zero per-frame Compose recomposition or brush/filter allocations. Replaced duplicate horizontal reflection `AsyncImage` instances with single-render `GraphicsLayer` mirroring, eliminated per-frame text re-layout and multi-row dynamic elevation shadows in `CylinderGameList`, and size-capped/cached Coil image requests.

## [v0.1.0-alpha.70] - 2026-12-31

### Added
- **Simplified 3-Theme System (`OLED`, `Dark`, `Light`) & Quick Settings Theme Stepper:** Streamlined ArcDS theming to **OLED** (true `#000000` pitch-black canvas with minimal pixel area lit), **Dark** *(default matte obsidian-slate glass `#070A10`)*, and **Light** (warm satin alabaster `#F2F5F9` daylight canvas with crisp dark-slate ink `#0F172A`), automatically migrating legacy themes non-destructively (`OLED_PITCH_BLACK → OLED`; legacy dark packs → `Dark`). Added a compact **Theme** stepper directly inside the **Right Quick Settings Drawer** (`SELECT`) for instant switching anywhere, adapted system bars, hubs, metadata panes, 3D Cylinder List rows, Cover Flow captions, Top Medallion Bar, App Drawer, dialogs, and On-Screen Controller Keyboard to Light mode — while keeping Console Cards in their signature brand colors, Box Art untouched, White console logos auto-contrasted on Light metadata surfaces, Single-Screen game-art backdrops frosted in warm alabaster, and Dual-Screen Screen 2 low-glare dark during active gameplay.
  ![Simplified OLED, Dark, and Light themes with Quick Settings Theme stepper](docs/changelog/feature-oled-dark-light-themes.webp)
- **Paired Background Motion (`Animated` / `Static` 0 FPS) & 6 New Console-Inspired Backgrounds:** Retired `Theme Default` in favor of independent **Background Style** (`16` visual designs + `Plain Canvas`, defaulting to **Soft Mist**) and **Background Motion** (`Animated` / `Static`, defaulting to **Animated**) controls in **Settings → Appearance → Theme & Motion**. Selecting **Static** (or enabling **Reduce Motion** / **Battery Saver**) renders a balanced `0 FPS` keyframe composition of the exact chosen design (even on Lite Performance Mode). Added 6 new dynamically console-tinted, zero-allocation procedural backgrounds tuned for `OLED`, `Dark`, and `Light`: **Monolith Towers**, **Liquid Mesh**, **Sonic Ripple Rings**, **Prism Cubes**, **Retro Pixel Cascade**, and **Topographic Contours**.
  ![Six new console-inspired procedural backgrounds with Animated and Static 0-FPS modes](docs/changelog/feature-animated-static-backgrounds.webp)

## [v0.1.0-alpha.69] - 2026-12-31

### Added
- **Flush Full-Height Right Quick Settings Drawer with View, Density & Sort Controls:** Redesigned the right-side Quick Settings drawer to sit flush edge-to-edge against the top, right, and bottom of Screen 1 with a crisp `1dp` vertical accent divider (no floating box margins or outer card border). Condensed into a single-column vertical list with slim Brightness/Volume sliders, context-aware **Console/Game View**, **Density** (when in Grid/List), and **Sort By** steppers on Library & RomM, and compact system toggles (`Wi-Fi`, `Bluetooth`, `Mute`, `Auto Brightness`, `Haptics`, `Android Settings`). Added persisted **Console Sort Order** (`A–Z`, `Release Year`, `Brand` — Nintendo → Sony → Sega → Microsoft → Atari → SNK → NEC, and `Console Type` — Handheld → Hybrid → Home Console → Arcade → PC & Other) and multi-console **Sort by Console** (`All`, `Recent`, `Favourites`, Custom Collections, RomM All Cloud).
  ![Flush full-height Quick Settings drawer with View, Density, and Sort controls over a full-bleed Single-Screen backdrop](docs/changelog/feature-quick-settings-sort-backdrop.webp)
- **3D Box Art & Spine Scraping (`Room v12`), Auto-Sized Console-Native Grids & 1:1 Physical 3D Game Boxes:** Added non-destructive `MIGRATION_11_12` (`box3dArtUrl`, `spineArtUrl`), ES-DE `3dboxes/` and `spines/` detection, ScreenScraper `box-2D` / `box-3D` / `box-2D-side` splitting (with live credential-gated fetching and `MISSING_ONLY` backfill), optional RomM 3D box/spine extraction, and **Settings → Appearance → Box Art Style** (`3D Box Preferred` / `2D Flat`). Added a 55-system North American retail millimeter catalog (`ConsolePhysicalCatalog`) powering:
  - **Auto-Sizing Console-Native Grids:** Single-console grids automatically reshape to each system's exact physical box ratio (wide `1.40:1` N64/SNES, tall `0.71:1` Xbox/PS2/GC/Wii DVD, slim `0.62:1` Switch, square `1:1` GB/GBC/GBA, jewel PS1/Dreamcast, longbox Saturn/Sega CD) with Smart Fit (`Crop` within `±15%`, else `Fit`) and **frameless floating transparent 3D boxes** with soft elliptical contact shadows and radial focus underglow.
  - **3D 1:1 Physical Game Boxes in Cover Flow Carousel:** Renders real relative proportions (`0.68×..1.08×` vs `190mm` DVD height), crisp authentic corners (`3–5dp`), flat `2D` front covers (zero double-3D), extruded left spines (scraped `box-2D-side` or material-styled procedural spines with vertical title & console monogram), realistic right opening edges (DVD clasp groove / ribbed jewel edge / cardboard tuck flap), vertical top/bottom edges, and baseline-aligned glossy floor reflections.
  ![3D physical-dimension retail game boxes with extruded spines and frameless floating 3D box Grid](docs/changelog/feature-3d-physical-boxes-auto-grid.webp)

### Fixed
- **Dual-Screen Calm Primary vs. Single-Screen Edge-to-Edge Background Art:** Removed cutout-clipped inner backdrops from Library and RomM stages so Dual-Screen Screen 1 stays calm with zero game/console background artwork (Screen 2 displays full art & video), while Single-Screen Game Library renders focused game art (`heroArt → screenshot → boxArt`) truly full-bleed edge-to-edge under a smooth dark readability vignette at `38%` visibility.

## [v0.1.0-alpha.68] - 2026-12-30

### Added
- **3D Cover Flow Carousel Upgrade, Bounce Physics & Solid Dark-Tinted Console Cards:** Upgraded the 11-card Carousel (`-5..+5`, circular wrap) to a Cover Flow presentation with steeper `±65°` uniform wing tilt, pinhole perspective foreshortening, gentle side desaturation (`35%`) + progressive shading (`55% → 88%`), outer `10%` edge fade, underdamped spring bounce (`dampingRatio = 0.68f`, `stiffness = 380f`), art-only card faces with a `1.5dp` hero accent border, glossy mirrored floor reflection + centered caption in Dual-Screen horizontal mode, and `4:5` portrait game cards. Unified console card & thumbnail backgrounds across Carousel, Grid, and List to a solid brand color darkened by `15%` toward obsidian (`#0A0C10`).
  ![Cover Flow Carousel with 65-degree wings, solid dark-tinted console cards, and floor reflections](docs/changelog/feature-coverflow-bounce-solid-cards.webp)
- **3D Cylinder List (`CylinderGameList`) & Updated Density Rosters:** Added a standalone, controller-friendly straight-on 3D horizontal cylinder list (`rotationX` only, `rotationY = 0°`, `rotationZ = 0°`, `13.5°` angular step, `320dp` radius, culled past `82°`, spring-bounce `dampingRatio = 0.64f` / `stiffness = 460f`, `1.09×` center pop-out with `+36dp` Z-lift perspective & console-accent highlight rim, cyber-slate glass rows with `44dp` box art thumbnails and optically dead-centered titles, D-pad & vertical touch-drag snap, plus a 12-game sample preview dataset). Streamlined density selectors by removing **XSmall** from Grid (`XLarge`, `Large`, `Medium`, `Small`) and replacing **Small / XSmall** in List with **Cylinder** (`XLarge`, `Large`, `Medium`, `Cylinder`), with automatic migration for saved preferences.
  ![3D Cylinder List drum and viewport-locked adaptive Grid with focus pop-out](docs/changelog/feature-cylinder-list-adaptive-grid.webp)

### Fixed
- **Adaptive Zero-Bleed Grid & List Scaling, Focus/Hover Pop-Out & Scroll-Up Cursor Fix:** Upgraded Grid and List metrics to scale columns/rows adaptively across screen sizes while preserving `4:3` console and `3:4` game aspect ratios, locking and clipping each scroll viewport strictly to exact whole-row dimensions (`popPaddingDp < spacingDp`) so zero off-screen cards bleed or cut off. Added spring-animated pop-out enlargement, radial accent glow, and elevated shadow on focused or cursor-hovered Grid tiles, and replaced raw `firstVisibleItemIndex` checks with explicit `topRow` window tracking (with touch-scroll resync) so pressing Up after scrolling down always keeps the cursor inside the visible viewport.

## [v0.1.0-alpha.67] - 2026-12-30

### Added
- **11-Card 3D Reel Carousel (Console Menu & Game Library, Local & RomM):** Redesigned the 3D carousel into a thin-card OLED Reel Carousel showing **5 smaller receding cards on each side** of a **large center focused card** (`-5..+5`, circular wrapping, color-preserving opacity fade `1.00 → 0.18`, progressive inward tilt capped at `66°`, `1dp` hairline rim brightening to platform accent on focus, diagonal accent fallback gradient, bottom readability scrim, and bottom-left accent dot + bold title + uppercase mono subtitle). Uses a **horizontal 100%-width reel** in Dual-Screen mode and a **vertical 50/50 split** in Single-Screen mode (`4:3` Console Reel left + Console Details right; `3:4` portrait Game Reel right + Box Art & scrollable Metadata left).
  ![11-Card 3D Reel Carousel in Dual-Screen and Single-Screen 50/50 modes](docs/changelog/feature-reel-carousel-views.webp)
- **Exact-Fit Zero-Cutoff Grid & List Views (5 Independent Densities) + Default Immersive Mode:** Added **Immersive Mode** (enabled by default across `MainActivity`, `CompanionActivity`, and `CompanionPresentation`, with edge-swipe peek and a toggle in **Settings → Display**) plus **Console View**, **Console Density**, **Game Library View**, and **Game Library Density** selectors in **Settings → Display → Library Layout**. Both Grid and List compute exact viewport-fitted row/column dimensions with row-aligned scrolling (`scrollOffset = 0`) for zero bottom cutoff across all 5 densities (**XLarge → XSmall**, remembered independently per view: Dual-Screen Grid `3×2`, `4×2`, `5×3`, `6×3`, `8×4`; Single-Screen Grid `2×2`, `2×3`, `3×3`, `3×4`, `4×5`; List `4`, `6`, `8`, `10`, `13` visible rows), keeping the **A–Z fast-scroll rail** on Games.
  ![Exact-fit Grid & List densities and default Immersive Mode controls](docs/changelog/feature-grid-list-densities-immersive.webp)
- **Dual-Screen Screen 2 Box Art + Video/Screenshot Game Showcase:** Enhanced Screen 2's game dossier frame to overlay a crisp uncropped **Box Art** card bottom-left alongside active gameplay video/screenshot previews (clear of the mute badge) and promote Box Art as the high-resolution primary frame when no video or screenshot is available.

## [v0.1.0-alpha.66] - 2026-12-30

### Added
- **Full ArcDS Codebase, Package & Storage Rebrand with Non-Destructive Auto-Migration:** Refactored all internal Kotlin packages (`com.kvn92.arcds`), Android `applicationId`, Room database (`arcds.db`), DataStore (`arcds_settings`), logs (`arcds_issues.log`), and OTA installer filenames (`ArcDS-...apk`) to **ArcDS**. On startup, existing `/ConsoleFrontEnd` storage folders cleanly rename to `/ArcDS` (or merge missing subfolders non-destructively when both exist), `console_frontend.db` + `-wal`/`-shm` sidecars and `launcher_settings` auto-migrate seamlessly, and legacy URIs stay compatible.
- **ArcDS Jewel-Glass Halo Top Page Medallions (`START`):** Redesigned the 5 Top Page medallions (**Library, RomM, Achievements, Downloads, Settings**) to unify with ArcDS's visual DNA—arranging five balanced `~64dp` circular jewel-glass medallions along a subtle downward smile arc over a boxless pure black top-down gradient (with a smooth top-down glide and quick staggered entrance pop). Each medallion floats inside stationary broken-arc magnetic halo segments across a clean air gap and shares the 3D console cards' full-bleed diagonal jewel-tone gradient, `1dp` optical glass rim, diagonal glass sheen, and smooth jewel-tinted 3D bevel side wall in each hub's signature jewel palette—spinning continuously in 3D when hovered (with pill-free floating **Space Grotesk** ExtraBold titles, a glowing cyan active-page anchor dot, and corner status dots), resting flat and still at `0°` when unfocused, and firing a fast `720°` spin burst with a diagonal specular flash on selection.
- **Smart-Paced 15-Second Idle-Resting Backdrops & Cached Global Search Index:** Smart-paced slow ambient backdrops (`OBSIDIAN_MIST` capped at 18 FPS; `AURORA_CURTAINS` and `AMBIENT_ORBS` at 20 FPS) using cached unit radial gradient brushes with zero per-frame allocations and automatic **0 FPS rest after 15 seconds** of controller/touch inactivity (waking instantaneously on input), pre-lowercased `PreparedSearchIndex` with `60ms` query debouncing for lag-free Global Search, dual-display wattage threshold auto-scaling (`4.8W / 6.0W` for 2 screens), ART `<45%` young-gen heap sawtooth immunity, coalesced `>=500ms` telemetry sampling windows, accurate Phase 10 zero-retained GC leak grading, visible developer overlays during stress tests, and automatic `/ArcDS/logs/` saving after every stress run.
- **Smooth 60 FPS Touch-Scrolling & Bottom-Up / Top-Down Sliding App Drawer (`X` Tap):** Replaced the discrete static paged grid in the App Drawer with a continuous virtualized 5-column `LazyVerticalGrid` supporting 1:1 finger tracking, natural momentum flings, and A–Z rail jumps across both Single-Screen and Dual-Screen Screen 2, and unified the App Drawer transition so it slides smoothly **from bottom up on open** and **from top to bottom on close** (including live finger-tracking pull-down dismissal from the top drag handle or downward overscroll at the top of the grid).
- **Handheld 60 FPS Optimization Suite (Device Profiles, Selective Asset Scaling, 100k-ROM RAM Reduction, Seamless Game Switching, Wallpaper FPS Caps & Dual-Screen 60+ Hz Lock):** Added an end-to-end performance optimization engine across ArcDS:
  - **Device-Specific Optimization Profiles & Auto-Patching (`Settings → System → Device Optimization Profile`):** Automatically probes handheld SoC, RAM, CPU core count, and hardware identifiers (e.g. AYN Thor / Odin 2 / RP5 vs. Retroid Pocket Duo Lite / RG DS / T618) to apply a tailored profile on first launch and post-update patches, with manual overrides (`Auto`, `Performance`, `Balanced`, `Lite`).
  - **Selective Asset Scaling:** Preserves smooth 60 FPS UI navigation animations on budget chipsets while selectively downgrading only the heaviest multi-pass procedural shaders and backdrop blooms to lightweight Obsidian Mist.
  - **Seamless Auto-Close on Game Switch (`Settings → System → Seamless Auto-Close on Switch`):** Automatically closes background emulators when launching a new game (using Shizuku force-stop when authorized or standard Android background reclaim fallback) to free RAM and CPU immediately without opening the Android app switcher, while always protecting Screen 2 and excluded emulators.
  - **Large-Library RAM Reduction (>70% Heap Savings up to 100,000 ROMs):** Switched resident library observation to a lean SQLite Room projection (`observeLocalCatalogSlim`) paired with canonical string interning (`CompactStringPool`) and a bounded 64-entry on-demand LRU hydration cache (`GameDetailHydrationCache`) so full descriptions, notes, developer/publisher dossiers, and video previews load lazily for active focus and menus.
  - **Video & Live Wallpaper Performance Controls (`Settings → Appearance → Video & Wallpaper Performance`):** Tunes live backdrop frame pacing (`Auto`, `60 FPS`, `30 FPS`, `15 FPS`, `Static`), particle density, decode resolution, and Screen 2 gameplay video autoplay/settle timing.
  - **Faster Parallel Scraping & Dual-Screen 60+ Hz Refresh Lock (`Settings → Appearance → Dual-Screen Refresh Rate`):** Parallelized all 4 per-game artwork slots (`boxArt`, `heroArt`, `clearLogo`, `screenshot`) across hardware-scaled worker pools (`3–6x`) with zero artificial inter-batch pauses, and locked both Primary and Screen 2 Companion windows against dual-screen half-refresh (`30 Hz`) drops (`Auto 60+ Hz`, `60 Hz`, `Native Max`, `System`).
- **Two-Stage Controller Shortcuts Overhaul:** Overhauled controller shortcuts across the launcher: **`Y` Tap** for Unified Search (or inline filter in App Drawer), **`Y` Hold** (`0.2s` intent delay + `0.4s` charge) to Favorite a game or Pin an app, **`X` Tap** to toggle the Dedicated App Drawer, **`X` Hold** (`0.2s + 0.4s`) for Game/App Options, **`START`** for the 5-Medallion Page Bar, **`SELECT`** for Floating Quick Settings, **`LB`/`RB`** for fast jumps & drawer tab switching, **`L3`** Smart Context, **`R3`** Batch Multi-Select, and **`Right Stick`** synopsis & Quick Settings sliders.
- **Strict Dual-Screen Stress Test Lockout (Hold `B` 1.5s Only) & Vigorous 2-Minute Autopilot:** Upgraded the ~120-second, 10-phase Full-App Developer Stress Test (`Settings → Developer → Maintenance & Stress Tests`) to lock out 100% of touch, analog sticks, triggers, virtual controls, and buttons across both Screen 1 and Screen 2 while running — leaving **Hold `B` for 1.5 seconds** (displayed via a non-interactive **LOCKED • Hold `B` (1.5s)** HUD badge with a `360°` circular crimson ring fill) and app backgrounding as the only exits. Intensified every autopilot phase with high-cadence `isRepeat` 3D carousel bursts, multi-console (up to 3) split game-list hammering (`Hold X` Options, `L3`, `R3`, A–Z rail), 2x tours of the `START` 5-Medallion Bar, `X` App Drawer + `SELECT` Quick Panel + `Y` Search torture, **4-way parallel read-only Room DB query storms**, and **3 consecutive Coil RAM eviction → artwork re-decode → `TRIM_MEMORY_RUNNING_LOW` recovery cycles**. Fix remediation from AYN Thor stress testing: honored foreground `TRIM_MEMORY_RUNNING_LOW (10)` callbacks to immediately reclaim Coil RAM cache, eliminated 2 MB SQLite `CursorWindow` ashmem floods in Phase 8 via slim catalog projections, moved stress orchestration and mid-phase telemetry ticks off `Dispatchers.Main` without `/proc/self/smaps` UI stalls, fixed Android 13 Scudo `nativeHeapMb` reporting via `summary.native-heap`, and scaled PSS health thresholds by device RAM capacity.
- **Console Showcase Unification & Larger Hero Carousel Card:** Enforced a strict single-line `Manufacturer • Release Year • Games` metadata header across all 55 consoles/folders (compact `" • "` separator + smooth auto-fit down to `11.5sp` so `"Games"` never wraps onto a second line), enlarged and optically unified all console logos (~20–25% larger with cached `AlphaTrimTransformation` stripping inconsistent transparent PNG margins before aspect-preserving `ContentScale.Fit`), and significantly enlarged the focused center 3D carousel card (`1.28x`) while preserving the exact size of unfocused neighbor cards (`0.74x / 0.60x / 0.48x`) with zero overlap or corner clipping.
- **ArcDS Rebrand, Custom Dual-Screen Obsidian-Cyan Logo & Coordinated Dual-Screen Cold-Boot Reveal:** Rebranded the handheld launcher to **ArcDS** (*Handheld OS*) with a custom matte-obsidian & electric-cyan dual-screen adaptive launcher icon (plus monochrome Material You icon), vector `ArcDsBrandMark` and `ArcDsWordmark` lockups across Settings, Screen 2, Credits, and What's New, rebranded notifications/backups/diagnostic exports (`arcds_...`), and a synchronized dual-screen startup reveal across Screen 1 and Screen 2.
- **Dedicated App Drawer (`X` Tap):** Promoted Android Apps out of the main hub strip into a dedicated App Drawer retaining the curved left category rail + A–Z fast-scroll grid, always opening fresh on **All Apps A–Z**. In Single-Screen mode it glides up full-screen from the bottom (`X` tap or bottom-edge swipe up) with full gamepad support (`Y` inline filter, `Hold Y` quick-pin to Home, `Hold X` App Options); in Dual-Screen mode it opens touch-only on Screen 2 while browsing hubs so Screen 1 retains full gamepad focus.
- **Floating Right-Side Quick Settings Drawer (`SELECT`):** Slides in on Screen 1 over a 45% tap-to-close scrim with a compact vitals strip, horizontal Brightness & Volume sliders (`Right Stick` adjusts Brightness Up/Down and Volume Left/Right), and 6 essential tiles (**Wi-Fi, Bluetooth, Mute, Auto-Brightness, Haptics, Android Settings**).
- **Developer Mode Spike Profiler, Subsystem Tracers, Live Debug Overlays & Maintenance Tools:** Expanded **Settings → Developer** into a full toggleable diagnostics suite (all switches OFF by default, with plain-English layman explanations on every setting row and strictly technical engineering diagnostics inside recorded logs & exports). Includes a **Fast Spike & Leak Profiler** (`1.5s` foreground sampling that auto-pauses during gameplay, instant `FrameMetrics` stage hitch dumps `>100ms` / `>32ms` GPU/Sync, sudden CPU/RAM/GPU/Power/Thermal delta spikes, monotonic 5-window memory-leak slope + `WeakReference` leak watchdog, Android 11+ `ApplicationExitInfo` OOM/native-crash import, 24-entry breadcrumb trail, active thread stack traces, and `250`-log rolling retention), **5 Subsystem Tracers** (Gamepad & Focus Navigation, Launch Intent Inspector, RomM/Scraper/Coil Decode Timing, Dual-Screen Lifecycle, and Video Preview Playback), **4 non-focusable touch-passthrough On-Screen Overlays** (Live Telemetry HUD with 3-second spike pulse pill, Live Input & Focus badge, Artwork Cache Source & Decode Size tags, and Dual-Screen Display ID & Focus pills on both screens), **4 One-Tap Maintenance & Stress Tools** (Full Diagnostic Bundle export, Force GC & Leak Check, Low-Memory Trim Stress Test, and Coil RAM Cache Clear + Stats), plus category filter chips (`All`, `Crash`, `CPU`, `GPU`, `RAM/Leak`, `Power`, `Traces`) and Power/Thermal & FrameMetrics stage cards inside **Developer Diagnostics**.
- **Unified Dual Screen split arcade wheel & Screen 2 video showcase dossier (Library & RomM Server):** Brought the Single-Screen 45/55 C-curved 3D arcade wheel and fish-eye alphabet rail to **Dual Screen Mode**, dedicating the Top Screen left pane to the **whole uncropped box art with clear logo or title anchored below it**, and transforming Screen 2 into a rich game dossier: **Top-Left** auto-playing muted gameplay video preview (`400ms` settle debounce, tap preview frame to toggle sound on/off, fallback order **Video → Gameplay Screenshot → Fan Art → Console Emblem**), **Top-Right** clear logo or title with Developer, Release Year, Genre, and a **color-coded Metacritic rating badge** (Green `75+`, Amber `50–74`, Red `< 50`) that automatically falls back to a General Star Rating when Metacritic isn't available, and **Bottom Half** dedicated game description with slow automatic vertical marquee scrolling after a brief pause (respecting manual touch scroll, Reduce Motion, and Battery Saver).
- **Scraped gameplay video & Metacritic persistence (`Room v11`):** Added `MIGRATION_10_11` (`videoPreviewUrl`, `metacriticScore`) and wired ScreenScraper normalized gameplay videos (`video-normalized` / `video`) plus RomM screenshots, video previews, untruncated descriptions, and Metacritic scores into both Local Library and RomM Server.
- **C-curved 3D arcade wheel game list & glass-rimmed 50/50 preview stage:** Upgraded Single-Screen game and collection lists (`45%` left preview / `55%` right wheel) with a left-bowing `(` 3D arcade wheel (`-6dp` active center jut toward the box art, progressive scale taper & depth dimming, `±6.5°` fast-scroll velocity tilt, uniform `64dp` two-line-ready rows with gliding neon pill & specular sheen sweep, single-tap boundary wrap vs held stop, soft magnetic center settle after touch flings, mixed-folder console tags, and an optional non-default sort/filter chip). The left 50/50 stage pairs a `1dp` glass-rimmed, console-tinted box-art showcase (instant on single D-pad taps, `95ms`-debounced directional slide + `±4°` 3D tilt during held scroll) with left-aligned game synopses and choreographed depth-zoom folder transitions.
- **Fish-eye alphabet rail & lingering slow-dissolve center letter badge:** Focusing the right `# / A–Z` rail via D-pad `Right` or touch-scrubbing triggers a smooth fish-eye magnification wave (`1.36x → 1.18x → 1.06x` + leftward proud bump), stronger tactile rail detents, and a dead-center frosted glass letter + game count badge (`"42 Games"`) that stays continuously lit while your focus or finger remains on the rail, morphs letters crisply (`110ms`) in place, holds at full brightness for `1.2s` after leaving the rail, and dissolves smoothly in place over `850ms`.
- **Concise 3-sentence left-aligned collector synopses (all 55 systems):** Summarized all 55 built-in console synopses (plus folder summaries) to 3 crisp sentences (~45 words) highlighting hardware era, defining innovation, and collector legacy — keeping the console wordmark and `Manufacturer • Year • Games` header centered while left-aligning the synopsis inside a balanced readable column (automatically upgrading stale 1-sentence bios, generic RomM placeholders, and longer cached Room bios).
- **Colored, White & Black console logo variants & Soft Obsidian Mist background:** Added **Console Logo Style** (`Colored` / `White` / `Black`, defaulting to `Colored`) under **Settings → Appearance** and **Soft Obsidian Mist** (`OBSIDIAN_MIST`) as the calm console-tinted ambient radial mist backdrop.

### Changed
- **Streamlined Screen 2 console showcase (removed redundant per-console Recent Plays):** Removed the per-console `RECENT PLAYS` row from the console details showcase (covered cleanly by the dedicated **Recent** folder) so console logos, metadata, emulator/playtime stats, and collector synopses stay calmly centered on Screen 2 with zero vertical layout shift between systems.
- **Curved-wing obsidian-glass Top Page Visor (`LT / RT`):** Redesigned the drop-down Top Page Bar into a flush top-edge curved-wing OLED visor echoing ArcDS's curved blade silhouette, tinted by the active console accent with an ArcDS electric-cyan crown hairline, soft top-edge backdrop vignette scrim, springless glide motion, compact `LT`/`RT` trigger caps tucked beside the 5 fixed-position hub icons, a glowing radial fill sweep + neon dwell ring, active hub anchor dot, and a centered fixed-width frosted glass label pill that crossfades full page titles (`Library`, `RomM`, `Achievements`, `Downloads`, `Settings`) without clipping or shifting icons.
- **Full-bleed jewel-tone signature-color console cards:** Replaced the dark card bezel and black inner wells on all 3D console carousel cards (vertical & horizontal) with full-bleed diagonal rich jewel-tone gradients matched to each platform or folder's signature palette, finished with a crisp glass rim, subtle catchlight, soft center shadow vignette behind hardware art, and matching jewel-tinted 3D bevel walls.
- **Unison compact details-pane logos, sleeker details pane & larger Maker • Year • Game Totals:** Standardized all console logos, built-in folders (`All Games`, `Favourites`, `Recent`), and custom `Collections` (matching leading collection icon + uppercase title lockup respecting `Colored` / `White` / `Black` variants) in the details pane to a uniform, slightly smaller optical height, tightened the details pane footprint (`59%` carousel / `41%` details in Single-Screen landscape), and enlarged `Manufacturer • Release Year • Game Totals` (`16sp` Single Screen / `17.5sp` Screen 2) for stronger scannability.
- **7-card (3 per side) unclipped curved 3D drum console carousels (Library & RomM Server):** Expanded both Single-Screen vertical and Dual-Screen horizontal console carousels to show **3 consoles on each side** (`-3, -2, -1, [0], +1, +2, +3`) with oversized 3D frustum bleed-padded `RenderNode` containers so perspective-flared near corners and beveled side walls never slice flat. Features a natural `3.80x` camera perspective, progressive curved drum tilt (`0° → ±38° → ±50° → ±60°`), outward-tapering 3D bevel walls (`8.5dp → 6.0dp → 4.0dp`), a phase-locked collision-free `14dp` clear air gap between the hero (`1.08x`) and 1st neighbor (`0.74x`) even mid-scroll, generous half-card tucked peeks on `±2` (`0.60x`) and `±3` (`0.48x`) with soft true-bezel edge bleed on the 3rd card, full top-to-bottom vertical drum height clear of `[L3] Search`, and 100% solid opaque slabs with progressive dark depth shading (`0% → 50%`).
- **Clean halo-free console logos & watermark-free game list backdrop:** Removed radial ovals behind console wordmarks (using pixel-level RGB lift for dark-ink colored logos on OLED black) and suppressed blurred cover watermarks behind Single-Screen and Dual-Screen game lists so box-art spines and curved rows sit cleanly over dark console-accent mist.

### Fixed
- **Smoothed Screen 2 & Single-Screen console-browsing transitions:** Replaced the unidirectional upward slide and double-retriggering metadata keys on `ConsoleDetailsCard` with wrap-aware directional glides (`HORIZONTAL` on Dual-Screen Screen 2 matching Screen 1's Left/Right carousel, `VERTICAL` on Single Screen), adaptive rapid-scroll settle debouncing (`0ms` on single taps, `105ms` settle on held flicks), strict console-ID transition keying, cached frame-0 logo aspect ratios with `±2` background Coil memory pre-warming, and synchronized debounced Screen 2 ambient backdrop accents.
- **Eliminated 3D console carousel end-of-scroll settle stutter (Horizontal & Vertical):** Removed the `±1 / ±2 / ±3` neighbor spacing step discontinuity, `abs(offset) < 0.06f` bevel wall & drop-shadow sign-flip snaps, and specular seam pop at `offset = 0`, and replaced the restarting lerp with a continuous critically-damped glide (`zeta = 1.0`) that preserves touch-fling momentum and cruises smoothly while holding D-pad or stick on both carousels.
- **Universal multi-aspect game list box-art containment (Single Screen & Dual Screen):** Replaced height-locked `aspectRatio` box-art sizing with exact `BoxWithConstraints` multi-aspect containment (`BoxArtFitMath`) so wide horizontal SNES/N64 covers, square CD cases, and tall portrait boxes all fit strictly inside the left pane across a clean `12dp` gutter with zero text overlap, vertically centered with a tight `1dp` glass rim and console-tinted shadow, fixed bottom title/Clear Logo anchor in Dual Screen, instant swap on single tap, and smooth crossfade while scrolling.
- **Eliminated `MainActivity` cold-start `SurfaceSyncGroup` 1000ms timeout:** Declared `sensorLandscape` directly on `MainActivity` so Android opens in landscape from frame 0 without a mid-`onCreate` rotation sync, moved floating controller SVG silhouette parsing & bitmap rasterization off `Canvas.onDraw` onto `Dispatchers.Default`, moved startup log/telemetry disk I/O and Shizuku binder checks off the main thread, skipped no-op immersive system-bar re-hides when already hidden, and deferred non-critical `onResume` housekeeping until after the first frame commits.
- **Clean Screen 2 game dossier crossfades & Compose lint fix:** Bound `CompanionMetadataDossierColumn`'s `AnimatedContent` directly to its `CompanionGameShowcaseData` target state (keyed by `gameKey`) so exiting and entering game dossiers each render their own artwork, metadata, ratings, and download progress cleanly during transitions, resolving the `UnusedContentLambdaTargetStateParameter` lint error in `:app:lintDebug`.
- **Reliable Android update installer prompt & Update App / Open App notifications:** Fixed the in-app updater silently failing to display Android's update prompt when pressing Install by always staging verified APKs in internal cache (`FileProvider` `<cache-path>`), attaching `ClipData` and explicit URI read grants, removing breaking `FLAG_ACTIVITY_CLEAR_TOP` / `ActivityOptions.setLaunchBounds(null)` flags on translucent `PackageInstaller` dialogs, wiring `CompanionActivity` as a dual-screen foreground starter, adding a `PackageInstaller.Session` fallback, surfacing install errors/permission prompts cleanly on `ReadyToInstall`, and posting high-priority Android notifications for **"Update Ready — Update App"** and post-install **"Console Front-End Updated — Open App"** (`MY_PACKAGE_REPLACED`).
- **Eliminated 3D side-card corner guillotining, mid-scroll card overlap & early bottom stage cutoff:** Fixed offscreen layer-bounds clipping on tilted side cards by keeping resting `-3..+3` slabs at `100%` opacity inside frustum-bleed-padded bounds, prevented mid-transition overlap between the hero and `±1` neighbor across all sub-phases, removed the outer `46dp` bottom landing cutoff so the vertical 3D drum spans `100%` screen height (isolating steady bottom controller-prompt margin to the right details column and game lists), and used continuous float `zIndex = -abs(offset)` across wrap seams.


## [v0.1.0-alpha.43] - 2026-12-28

### Added
- **Brand-accordion Emulator Profiles:** **Settings → Emulators** now mirrors the Settings layout. Consoles are grouped into 9 brands (Nintendo, Sony, Microsoft, Sega, …); `A` expands a brand, `A` on a console moves to the right-hand cores pane and condenses the curved left rail, and only `B` steps back up the hierarchy. D-pad Up reaches the header (**Optimize RetroArch** `LB`, **Optimize Performance** `RB`, **Refresh Pack** `RT`, **Back** `B`). Inside a core card, Left/Right moves between **Set Default**, **SCR** (`X`) and **Remove** (`LT`) / **Get** (`Y`). Every button shows its controller glyph inline, and the idle bottom glyph bar now appears on this page.
  ![Brand-accordion Emulator Profiles with inline shortcut glyphs](docs/changelog/feature-emulator-brand-profiles.webp)
- **Keyboard text shortcuts & Clipboard Tray:** Long-press the keyboard preview box to get **Select All / Copy / Cut / Paste**. A new **Clips** key (after **Paste**) and a badge button on the preview bar open a 2-column Clipboard Tray: D-pad to move, `A` pastes and returns to the keys, `Y` pins, `X` deletes, `B` goes back. Keeps the 25 most recent clips plus all pinned ones across restarts, and never saves text from password or other secret fields.
  ![Keyboard long-press shortcuts and Clipboard Tray](docs/changelog/feature-keyboard-clipboard.webp)

### Changed
- **Unified menu typography:** The Blades menu, the Downloads left pane and the Settings left pane now share one text style: Space Grotesk at 17sp that grows to 19sp on the focused row, matching weights (Medium → Bold for the current page → ExtraBold when focused), 20 → 24dp icons and the same 10sp mono status badges.
  ![Unified menu typography across Blades, Downloads and Settings](docs/changelog/design-unified-menu-typography.webp)

### Fixed
- **Switching ROMs in the same emulator:** Backing out of WatermelonDS/melonDS (or Dolphin, PPSSPP, RetroArch and other standalone emulators) and picking a different game now cold-restarts the cached emulator so the new ROM actually boots instead of staying stuck on the old one or a blank screen. Re-launching the same game still resumes normally.

## [v0.1.0-alpha.42] - 2026-12-27

### Added
- **Per-app & per-emulator Screen Launch Routing:** Added **Default Game / Emulator Screen** and the full-screen **Screen Launch Routing** manager under **Settings → Appearance → Display** (2 tabs: **Android Apps** | **Emulators & Cores** via `LB`/`RB`, filters via `LT`/`RT`, search via `Y`, 3-state `Default` / `Top` / `Bottom` overrides) plus a quick **`X` Screen** toggle badge directly inside **Settings → Emulators**. When a game launches on the Bottom Screen, the launcher remains interactive on Top.
  ![Per-app and per-emulator Screen Launch Routing manager](docs/changelog/feature-screen-launch-routing.webp)
- **Top-edge electric-cyan download light bar:** Replaced the bulky RomM download bar with an ultra-thin `#22D3EE` beam anchored flush along the very top edge (`y = 0`) across every page except **Downloads**, tracking ROM downloads, app updates, and the artwork scrape queue per item with a white-hot leading tip spark and an emerald-white top-right corner flare that fades smoothly at 100%.
  ![Flush top-edge electric-cyan download light beam with tip spark and emerald completion flare](docs/changelog/feature-top-download-beam.webp)
- **WatermelonDS, Azahar RF & Eden Duo presets:** Added **WatermelonDS** (`me.magnum.melondualds`, `#1` DS with RetroAchievements enabled), **Azahar RF** (`io.github.rfandango.azahar`, `#1` 3DS), and **Eden Duo** (`dev.igawa6.edenduo`, `#1` Switch & Switch 2), with automatic detection for dual-screen emulator sessions and auto-healing of custom launcher-menu aliases (`RomListActivity` / `DefaultIcon` / `MainActivity`).

### Changed
- **Sculpted OLED Glass popups & direct `A`/`X`/`Y`/`B` shortcuts:** Redesigned all 7 centered popups (**Pre-Launch RA Warning**, **Launch Error**, **Multi-Disc Picker**, **Folder Reset**, **New/Manage Collection**, **Game Text Edit**, and **Search Overlay**) with `#05070C` OLED Glass styling, glowing top hairlines, blurred backdrops, mini game box-art header thumbnails, and physical button-glyph action plates (`A`/`X`/`Y`/`B` execute immediately without D-pad scrolling).
  ![Sculpted OLED Glass launch warning popup with box art and direct A/X/Y/B controller-glyph plates](docs/changelog/feature-oled-launch-popup.webp)
- **Smaller real-world Floating Controllers:** Replaced hand-approximated shapes with 11 real monochrome silhouettes from `libretro/retroarch-assets` (**DualSense**, **DualShock**, **Xbox Series**, **Duke**, **Xbox 360**, **SNES**, **N64**, **GameCube**, **Genesis**, **Saturn**, **Dreamcast**), rendered as crisp etched vector line-art with soft inner tint and scaled ~42% smaller (`~41–48dp`) across open OLED pitch black. Attributed under **Settings → System → Credits**.
  ![11 smaller real-world etched Libretro controller silhouettes drifting across OLED black](docs/changelog/feature-refined-controllers-bg.webp)
- **Zoomed-out, easier-to-navigate Changelog:** Replaced the tall vertical feed with a slim 1-row top header (`[LT] version [RT]` now works on **both** `Summary` and `Full Notes`, compact stat badges, `[LB] Summary | Full Notes [RB]`, `[B] Close`), a **3-column Summary grid** and **2-column Full Notes grid** fitting 6–8 cards at once, full 2D D-pad focus with `A`/`X` screenshot zoom lightbox, and bundled illustrations for the latest 5 releases.

### Fixed
- **Keyboard touch input:** Removed premature `keyBounds.clear()` calls on mode/keyset updates, absorbed chrome taps on the keyboard root panel, stopped aborting drags on consumed child events, and added per-key disposal cleanup so touch typing works reliably across all keyboard layouts.
- **WatermelonDS direct ROM launching:** Launches DS ROMs straight into `me.magnum.melonds.ui.emulator.EmulatorActivity` using `${applicationId}.LAUNCH_ROM` with read-granted content URI instead of falling back to the emulator menu screen.

## [v0.1.0-alpha.41] - 2026-12-27

### Added
- **Expanded Apps categories & manual recategorization:** Added **Streaming**, **Media**, **Utilities**, and **Social** alongside **All**, **Games**, **Emulators**, and **Pinned** (auto-classified from Android `ApplicationInfo.category` plus package/label heuristics). Empty categories hide automatically (keeping **All** & **Pinned** visible), and you can manually override any app's category from its Quick Options drawer.
- **On-key controller shortcut glyphs:** Added scaled-down real physical `ControllerGlyph` badges matching your selected console family (AYN/Nintendo/PlayStation/Xbox/Dreamcast) and face-button swap setting directly on keyboard keys (`X` on **Backspace**, `Y` on **Space**, `LT`/`L3` on **Shift**, `RT`/`R3` on **`#+=`/`ABC`**, `START` on **Next/Done**, `LB`/`RB` cursor steppers beside the preview bar, and `SELECT` on the **Dual/Std** badge), and removed the bottom legend bar.
- **Smart IPv4 auto-dot typing on Server / IP fields:** Automatically inserts dots as you type IPv4 octets (switching cleanly back to hostname typing when you enter a letter or port) and adds a dedicated `.` / `:` strip right next to `0` on the numbers row.

### Changed
- **3D console carousel RecompLauncher polish:** Refined concave inward tilt (`0° -> ±30° -> ±36°`, `cameraDistance = 9f * density`), extruded darker `0 -> 11dp` 3D side walls with a subtle highlight bevel on the corner seam, tightened `±1` overlap tucked behind the hero card with strict `-abs(delta)` `zIndex`, smoothed `360ms` zero-bounce ease-out glide, and switched cards to 100% solid opaque (`alpha = 1f`, zero offscreen overdraw) with a stronger progressive dark scrim.
- **Full-screen bouncing Floating Controllers:** Replaced the diagonal center-clustered drift with a real-time 2D elastic collision simulation spreading **10 controllers** across the full viewport so they bounce smoothly off screen edges and one another (with mild spin kicks on collision), freezing cleanly under Reduce Motion.
- **True edge-to-edge Game Box Art zoom:** Removed inner padding during unfocused zoom-fill and raised the aspect-fill ratio ceiling so wide, square, and portrait covers fill 100% of their card edge-to-edge, smoothly zooming out on focus/hover to reveal the full uncropped cover.
- **Top-Center OLED glass notification toast:** Replaced the bottom banner and removed stock Android `Toast.makeText` so every notification routes exclusively through a compact Top-Center OLED glass chip with a semantic accent left bar, icon, soft neon hairline border, instant replacement on back-to-back messages, and slide-down/fade animation.
- **Gapless, role-differentiated keyboard:** Switched to a flush `0.dp` grid with crisp `0.5.dp` internal hairlines and rounded outer corners, giving distinct tonal roles to **Letters** (charcoal), **Numbers** (slate-blue), **Space** (graphite with center tick), **Backspace** (coral), **Shift** (amber, brighter when active), and **Next/Done** (hub accent).

### Fixed
- **Safe `START` close & RomM `Next` focus:** Pressing `START` on the keyboard now saves your live-typed text and backs out cleanly without prematurely submitting forms or failing RomM login. Also fixed the RomM **Server URL** and **Username** fields so `Next` advances to the next field instead of submitting early, and `Done` on the password/token field focuses **Connect** instead of auto-logging in.

## [v0.1.0-alpha.40] - 2026-12-27

### Added
- **Floating Controllers animated background:** Added a new crisp vector line-art animated background featuring **8 iconic controllers** (**PlayStation DualShock & DualSense**, **Xbox Series & Original Duke**, **Nintendo SNES & N64**, **Sega Genesis 6-button & Dreamcast**) drifting across near/far depth layers with higher OLED contrast (`~30–36%` outline opacity + soft inner tint), synced to focused console/hub accents on both screens.

### Changed
- **Default theme switched to `OLED Pitch Black` + `Floating Controllers`:** Set `OLED Pitch Black` and `Floating Controllers` as the new default look (with a one-time migration on update; still freely changeable anytime in **Settings → Appearance**).
- **3D console carousel & full-bleed Library / RomM:** Removed top-left titles (`LIBRARY`, `ROMM`), top-right `01 / 12` index numbers, and RomM `Sync`/`Queue` chips on landing pages (`Y`/`X` remain in tappable bottom prompts; active RomM downloads float at the top). Expanded the carousel to **6 cards per side** (`±6` gently bleeding off edges), enlarged the center hero card (`~280dp` on AYN Thor), added progressive opacity fade + dimming, locked icons flat 1:1 with their 3D card tilt (`15%` breathing-room padding), and centered Logo + metadata vertically between the hero bottom and bottom edge of the screen.
- **Uniform optical logo sizing:** Trimmed transparent padding across all `58` console and folder logos (`xbox`/`xbox360` included) and added optical-area normalization (with `27dp` matching cap height across `ALL GAMES`, `FAVOURITES`, `RECENT`, and Custom Collections) inside a fixed `56dp` slot.
- **Localized idle black gradients & larger text/glyphs:** Replaced full-width top/bottom idle scrim bars with tight 2D feathered gradients hugging only the top Game HUD (capped at `520dp`) and separate bottom-left / bottom-right button clusters. Enlarged the top Game HUD (`38dp` Clear Logo, `21sp` title, `13.5sp` metadata) and scaled physical button glyphs up `~1.18×` globally (`12.5sp` labels).
- **OLED Glass Blades menu redesign:** Widened the blade to `48%` with a sweeping `24dp` curve and double-pass glowing neon rim, replaced the small app icon header with bold tracked blade titles (`PAGES` / `QUICK SETTINGS`) + vitals, enlarged the borderless Pages list (`21sp → 24sp` focused), refined Quick Settings to borderless soft-glow tiles with semantic colors and thicker `9dp` sliders, and added a smooth horizontal scrim gradient behind the open blade.

## [v0.1.0-alpha.39] - 2026-12-27

### Added
- **Illustrated folder cards & console-style wordmarks:** Added transparent 2.5D studio cutout icons for **All** (console cartridge, iridescent CD/DVD disc, and handheld cartridges), **Favourites** (glossy ruby heart), **Recent** (silver numeral-free clock with teal rewind arrow), and **Custom Collections** (2-tier walnut game shelf), plus pure-white wordmarks (`ALL GAMES`, `FAVOURITES`, `RECENT`), while keeping monochrome icons for small headers and badges.
- **Ruby-rose `Favourites` accent:** Shifted `folder_favourites` palette colors to `#F43F5E` / `#FB7185` so the Favourites deck matches its heart illustration.
- **Developer Diagnostics summary card:** Added a live summary card under **Settings → Developer** displaying health status, crash/issue counts, RAM/CPU/jank/FPS telemetry, and log folder path, opening the diagnostics modal directly on press to mirror **Emulators**.

### Changed
- **Condensed zero-scroll Settings (`11 → 7` categories, `46 → 30` rows):** Reorganized Settings into **Appearance**, **Audio & Controls**, **Library & Media**, **Emulators**, **Services**, **System**, and **Developer** across `10` subsections with no left-rail scrolling or scrollbar; moved SteamGridDB under **Services** and updated the Emulators summary label to `55` consoles.
- **Removed console carousel spotlight overlay:** Removed the conical beam, white halo, glowing floor oval, and top-edge card glare from `ConsoleCoverFlowDeck` so the full-color focused 3D console card stands out cleanly against the monochrome B&W wings and `AtmosphericBackdrop` without extra GPU overdraw.

### Removed
- **Streamlined `16` settings for a cleaner layout:**
  - Removed ScreenScraper account UI and live ScreenScraper scraping (scraping now uses **Libretro Thumbnails** + optional **SteamGridDB**).
  - Removed the **Backups & Save Snapshots** rows (`5` rows).
  - Removed `4` duplicate **Developer** shortcut rows (kept inside the **Developer Diagnostics** modal).
  - Removed the `3` built-in **All / Recent / Favourites** folder visibility toggles (always shown).
  - Removed the **Immersive Full-Screen Mode** toggle (app is now always edge-to-edge).
  - Removed the **Custom Fallback Wallpaper** picker and **Custom Ambient Music Folder** picker (continues using `/ConsoleFrontEnd/music` with the built-in synth pad fallback).

## [v0.1.0-alpha.38] - 2026-12-27

### Improved
- **Lower idle CPU/GPU usage in backdrops & focus frames:** Cached static radial blooms and CRT scanlines in `AtmosphericBackdrop` via `drawWithCache`, deferred `AnimatedBackgroundLayer` phase reads into `Canvas` (eliminating 60fps recomposition on both Primary and Companion screens), reused a single `Path` across `SILK_WAVES`, `AURORA_CURTAINS`, `FLOATING_GEOMETRY`, and `CIRCUIT_PULSE`, trimmed wave curve segments, paused backdrop animations behind opaque full-screen modals (`PrimaryLauncherSurface`), and deferred `FocusFrame` scale/alpha/pulse reads to `graphicsLayer` / `drawBehind`.

### Fixed
- **Accurate `FrameMetrics` jank & FPS telemetry:** Updated `PerformanceTelemetryRecorder` to evaluate jank against `FrameMetrics.DEADLINE` on Android 12+ (eliminating false 100% jank warnings on triple-buffered dual-screen 60 Hz frames) and computed `estimatedFps` from actual delivered frame cadence (`measuredFrames / sampleWindowMs`).

## [v0.1.0-alpha.37] - 2026-12-27

### Fixed
- **Root-cause fix for `alpha.34`–`alpha.36` launch crash / black screen (255-slot DEX overflow):** Refactored `PrimaryLauncherSurface` from `259` flat parameter slots (which overflowed Dalvik/DEX's 8-bit `invoke-static/range` argument limit `255` and silently truncated call-site register counts to `3` in release builds, causing Android ART to fail class verification on Frame 1) into remembered `@Immutable` state and action-holder groups (~`20` parameter slots total, cutting lambda constructor slots from `258`/`251` down below `75`).
- **Permanent bytecode safety guard & startup hardening:** Added `MethodSignatureLimitTest` to inspect every compiled app `.class` method/constructor (including Compose `$default` overloads and restart lambdas) and fail builds if any method approaches the `255`-slot JVM/DEX limit; hardened `DeveloperLogSanitizer` regex redaction against strict ICU engines and guarded `CompanionActivity.resolveCurrentDisplayId()` against detached display contexts.

## [v0.1.0-alpha.36] - 2026-12-27

### Fixed
- **Startup black-screen ANR & heap starvation fix:** Enabled `android:largeHeap="true"`, tuned Coil startup memory/parallelism (`22%` RAM cache, `4` decode workers), split `GameDao` queries into SQL-level local-only (`observeLocalOnly` / `getLocalOnlyOnce`), slim cloud (`observeCloudForRomm`), and SQL count/ID projections, and stopped `SafRomScanner` from cloning or re-upserting cloud RomM rows on local scans.
- **Off-Main ViewModels & lazy cold-boot loading:** Moved `LibraryViewModel` and `RetroAchievementsViewModel` catalog flows onto `Dispatchers.Default`, replaced per-deck cover sorting with single-pass `O(N log N)` `LibraryPreviewCoverHelper`, lazy-gated `RommViewModel` cloud catalog loading until RomM is opened or synced, made `CompanionViewModel` cross-library search lazy while the search overlay is open, switched `DownloadsViewModel` to lightweight SQL counts, and coalesced `AppsViewModel` app refreshes and cold-boot storage scans.
- **Eliminated Main-thread disk/audio/Coil I/O & added ANR watchdog:** Removed `ensureAppFoldersCreated()` side effects from `defaultSubdir()`, made `DeveloperLogRecorder.preferredLogFolderDisplay()` non-blocking, serialized `AmbientBgmController` onto a background IO dispatcher, moved `GridThumbnailCoilInterceptor` cache lookups and bitmap scaling off `Dispatchers.Main`, rethrew fatal `VirtualMachineError`s instead of swallowing them, deferred `FrameMetrics` attach past Frame 1, and added a background Main-thread ANR watchdog writing `anr_main_thread.txt` to `/ConsoleFrontEnd/logs/`.

## [v0.1.0-alpha.35] - 2026-12-27

### Fixed
- **Immediate startup crash hotfix (3D carousel & draw guards):** Replaced static top-level `Paint` allocations and `canvas.saveLayer(...)` inside `ConsoleCoverFlowDeck` with `remember`-scoped `ColorFilter` / pure accent desaturation, and guarded every carousel `Canvas`/`drawBehind`/`drawWithContent` block and `Brush.radialGradient` radius against zero-sized draw passes.
- **Early startup crash capture & ImageLoader guard:** Added a pre-`AppContainer` bootstrap uncaught exception handler that mirrors redacted `crash_*.txt` logs to `/ConsoleFrontEnd/logs/`, app external `files/logs/`, and app-private storage, and guarded `ConsoleLauncherApp.newImageLoader()` against uninitialized `container` access.
- **Telemetry, thumbnail cache, coroutine scope & R8 DAO hardening:** Wrapped `FrameMetrics` ingestion in `try/catch`, skipped heavy cold-boot `Debug.getMemoryInfo` sampling during `onResume()`, guarded `Bitmap.Config.HARDWARE` copies in `GridThumbnailCache`, added `CoroutineExceptionHandler` guards to background scopes, moved chunked Room DAO helpers out of interface default `suspend` methods into extension functions, and added explicit R8 `-keep` rules for DAO classes/interfaces.

## [v0.1.0-alpha.34] - 2026-12-27

### Added
- **Xbox, Xbox 360 & Nintendo Switch 2 console folders (`52 → 55` systems):** Added built-in catalog definitions, folder aliases, emulator presets, hardware art, pure-white vector console logos, monochrome badges, and creator credits (**Crisco 1492**, CC BY-SA 4.0) in **Artwork & Credits** and `NOTICE.md`.
- **Settings → Developer crash & error logs:** Added an 11th **Developer** category (`46` total settings across `13` subsections) that captures uncaught crashes, caught errors, and warnings (with secrets redacted) in-app with one-press clipboard copy (`A` copy entry, `Y` copy all, `X` clear) and as plain-text files inside `/ConsoleFrontEnd/logs/` (falling back to app-private `filesDir/logs/`).
- **Developer live performance & resource telemetry:** Added foreground-only RAM/PSS, Java/Native heap, GPU graphics memory, Coil RAM cache, system free RAM, app CPU %, thread count, and `FrameMetrics` frame/GPU/sync/jank tracking with automatic high-usage warnings both in the **Live Performance** tab and exported to `/ConsoleFrontEnd/logs/performance_metrics.log`.

### Improved
- **Unique locked color theme per hub:** Assigned distinct accents across all 6 pages (**Library** Purple, **RomM** Cyan, **Apps** Emerald, **RetroAchievements** Gold, **Downloads** Crimson Rose, **Settings** Sunset Orange) with matching dual-screen Companion styling.
- **3D console carousel spotlight & monochrome wings:** Kept the center hero card at `1.24×`, shrunk outer wing boxes (`0.63× → 0.50× → 0.39× → 0.30× → 0.22×`), rendered unfocused cards in 100% black & white blooming smoothly to full color at center, added an overhead conical spotlight and floor pool, enlarged console logos (`50dp × 340dp`), and sealed card edges to eliminate bottom color bleed.
- **Real-world physical controller button glyphs:** Redesigned on-screen prompts to match authentic colors and hardware shapes for **AYN** (matte graphite), **Nintendo** (red/yellow/blue/green + molded `+`/`−`), **PlayStation** (obsidian + colored `✕ ○ □ △` + oval `OPT`/`SHARE` lozenges), **Xbox** (gem ABXY + round `VIEW`/`MENU` icons), and **Dreamcast** (bezel-ringed ABXY + downward triangle `START`), plus asymmetric bumpers, flared triggers, thumbstick caps, and split paired tokens (`LB/RB`, `LT/RT`, `L3/R3`).
- **Instant box art loading & hover zoom reveal:** Added an internal `280×360` WebP grid thumbnail cache (`cacheDir/grid_thumb_cache/`), raised Coil bitmap decoding to `8` parallel workers with `30%` RAM cache and `Dispatcher(64, 16)`, added unfocused zoom-fill that smoothly zooms out on hover/focus (`200ms`) to reveal full box art, and implemented two-stage progressive RomM covers (`104×136` small → `280×360` large, `180ms` blend).
- **RomM console-first priority sync & hover pre-warming:** Auto-loads `/api/platforms` immediately, opens cached consoles in `0ms` while prioritizing the active console fetch first, commits progressive console-by-console sync updates, pre-warms covers after `120ms` carousel hover, and cancels stale image requests so the active page loads first.
- **Bottom button glyph gradient scrim:** Added a smooth black-to-transparent vertical gradient behind floating bottom button glyphs for stronger contrast on bright artwork.
- **Root `B` opens Pages blade:** Pressing `B` when fully backed out on any hub now opens the Left Blade menu directly onto **Pages** (pressing `B` again closes it).

### Fixed
- **Quick Settings cleanup & Mute BGM fix:** Removed `Auto-Bright` and `Search` from Quick Settings so controls stay focused, and wired the system **Mute** toggle to silence `AmbientBgmController` while playing.

## [v0.1.0-alpha.33] - 2026-12-26

### Improved
- **Full-bleed 5×4 Games Grid (Library & RomM):** Expanded console folder grids from `4×3` (`12/page`) to **`5×4` (`20/page`)**, removed the permanent top console/game bar and page numbers, slimmed corner badges, dropped the duplicate background image decode inside `GameBoxArtCard` for 2× faster page loads, and added quiet next-page thumbnail prefetching.
- **Idle floating top game HUD:** When you pause inside a Library or RomM console folder, the focused game's **Clear Logo** (or bold shadowed title) and **`Release Year • Studio • Genre • ★ Rating`** smoothly fade in and slide down from the top edge over a soft dark fade scrim — synced with your bottom button glyphs timing (still reveals after `0.5s` idle even when glyphs are `Off` or during touch). Visible bottom button glyphs are now tappable.
- **Apps & Downloads curved-rail revamp:** Updated both **Apps** and **Downloads** to match **Settings** with the `14dp` curved collapsible left category rail (starting directly in the right content pane with the rail collapsed to icons; press `Left` at the edge or `B` to expand, `LB`/`RB` to switch categories). **Apps** now filters across `All`, `Games`, `Emulators`, and `Pinned` in a crisp **5×4** square-tile grid with zero page dots/numbers. **Downloads** uses borderless flush rows across `ROM Queue` (with inline text actions and active transfer pinned first), self-contained `App Updates` (check/install + What's New), and `Artwork Scrape` (missing/refresh/cancel directly in Downloads).

### Fixed
- **RomM Server lag, stuttering & artwork speed:** Decoupled D-pad focus navigation from query recomputation in `RommViewModel`, moved filtering/sorting/matching onto `Dispatchers.Default`, switched `AlphabetIndex` focus updates to O(1) in both RomM and Library, switched RomM browsing to lightweight `path_cover_small` covers with instant non-blocking Sync (removing upfront cover downloads), configured an authenticated Coil `ImageLoader` (`25%` RAM / `200 MB` disk cache, `RGB_565` downsampling), and automatically upgraded downloaded ROMs to high-res covers in the background.

## [v0.1.0-alpha.32] - 2026-12-26

### Improved
- **9-card 3D square console carousel:** Scaled the outer console boxes smaller and tighter so **9 boxes** appear at once (center hero + **4 on each side**), progressively shrinking (`1.24× → 0.72× → 0.58× → 0.46× → 0.36×`) and dimming (`0% → 22% → 42% → 60% → 76%`) outward from center with slot `±5` waiting off-screen for smooth glides.
- **RomM Server Library-parity redesign:** Replaced the flat storefront view with the exact same two-stage Library aesthetic — top-left `RomM` title with `Sync`/`Queue` chips, the 9-card 3D square console carousel (`All` + each server platform), Folder Depth Zoom transitions, `LibrarySpotlightHeader`, 4×3 paged `GameBoxArtCard` grid with live download progress bars and `On Device` checkmarks, and right-side `A–Z` fast-scroll bar.
- **Compact What's New changelog & smaller screenshot thumbnails:** Slimmed the header banner with inline category chips and replaced oversized stacked `16:9` banners with compact side-by-side thumbnails (`122dp` in Summary, `144dp` in Full Notes) so changes stay readable without constant scrolling (tap or press `X` to open the full-screen preview).

### Fixed
- **Strict Local Library isolation from RomM:** Kept **Library** restricted strictly to games stored on your device or SD card, separated downloaded RomM games onto dedicated local entries so both **Library** and **RomM** (`On Device`) stay accurate, pruned stale cloud rows on disconnect/resync, migrated any prior in-place downloaded `romm_*` entries safely, and excluded cloud games from backups, RetroAchievements matching, and bulk artwork scrapes.
- **Protected official console vector logos:** Prevented RomM platform syncs from overwriting built-in console logos or local game counts, and prioritized bundled pure-white vector logos over remote HTTP(S) `logoUrl` overrides.

## [v0.1.0-alpha.31] - 2026-12-26

### Added
- **Post-update What's New summary & visual changelog:** Automatically opens a concise executive briefing when launching after an update (rolling up skipped releases), with category stat chips, 2-column highlight cards, `LB`/`RB` switching to Full Notes, `LT`/`RT` version browsing, and inline `16:9` feature screenshots (`X` opens the full-screen preview).
  ![Post-Update What's New Summary](docs/changelog/feature-whats-new-summary.webp)

### Improved
- **Neat 3D square console carousel:** Updated the Library carousel to crisp 1:1 3D square boxes (`3dp` corners, zero glass sheen) with thick perspective-tapered 3D side walls, `1dp` mitered outlines, soft contact shadows under every box, `±28°–34°` concave tilt, slight overlap, and smooth zero-bounce ease-out motion.
  ![Neat 3D Square Console Carousel](docs/changelog/feature-3d-square-carousel.webp)
- **Curved Settings categories border:** Replaced the straight vertical divider with the matching `14dp` convex curved blade border, subtle rail fill, animated accent glow, and extra right padding across all 10 streamlined categories.
  ![Curved Settings Categories Border](docs/changelog/feature-curved-settings-rail.webp)
- **Scheme-less RomM IP login:** Enter a bare IP and port like `192.168.1.50:8080` without typing `http://` or `https://` — enables cleartext LAN HTTP, defaults IPs and local hosts to `http://` (domains/443/8443 to `https://`), and automatically falls back and saves the working scheme.
  ![Scheme-Less RomM IP Login](docs/changelog/feature-romm-ip-login.webp)

## [v0.1.0-alpha.30] - 2026-12-26

### Added
- **Live Emulators summary card:** Selecting **Settings → Emulators** shows an installed/total count and detected RetroArch build right inside the pane, and pressing `A` or `Right` (or tapping the card) opens the fullscreen Emulator Profiles manager directly (`B` returns to the category list).
  ![10-Category Settings & Live Emulators Summary](docs/changelog/feature-curved-settings-rail.webp)
- **Green Online Services status dot:** The **Online Services** category displays a live green dot when RomM or RetroAchievements is configured.

### Improved
- **3D physical console carousel redesign:** Made the hero center card taller and noticeably larger (`1.28×` vs `0.72×` neighbors down to `0.54×` outer wings) with a medium-sleek tilt (`±28° → ±40°`, `12.5f` camera depth) and deeper outer dimming (`0%` center → `32%` → `56%` → `73%` → `85%`) while keeping every card 100% opaque.
- **Zoom reveal & 3D card depth:** Side cards now show zoomed-in macro art (`1.55×`) that smoothly zooms out to reveal the full picture (`1.0×`) at center, paired with a shaded physical slab side-edge (`0–8.5dp`), inner shadow-box parallax, dynamic glass sheen, grounded floor shadow + reflection, and a razor-thin `1dp` translucent gradient hairline replacing the thick white border.
- **Console logo beneath the carousel card:** Moved the official white vector console logo below the hero card in place of the plain text title (folders/collections keep bold text titles), followed by a single compact dot-separated line (`Manufacturer  •  Year  •  Games`) with a debounced slow fade (`450ms` in / `350ms` out).
- **Streamlined 10-category Settings overhaul (`53 → 41` settings):** Reorganized into `Appearance`, `Audio`, `Display`, `Controls`, `Library`, `Artwork & Scraping`, `Emulators`, `Online Services`, `Backups & Saves`, and `System & Updates`. Sub-section headers only appear on multi-section categories (`Library`, `Backups & Saves`), `LB`/`RB` switches categories from either pane without auto-opening dialogs, and the left rail auto-scrolls smoothly on shorter displays while staying vertically centered when all 10 fit.
- **Relocated & folded Settings controls:** Moved **Floating Button Prompts** to **Controls**, moved **ScreenScraper** and **SteamGridDB** accounts to **Artwork & Scraping**, folded the **Haptics** toggle into **Vibration Strength** (`0%` = Off), and enabled **Swap Screens** in Quick Settings for both Real Dual Display and Simulated Dual Portrait.
- **Automatic update checks:** Daily background update checks (including pre-releases) are now always enabled automatically, with **Check for App Updates** displaying your currently installed version inline.
- **Smaller, leaner release APK (`53.6 MB → ~6.9 MB`):** Enabled R8 code minification and resource shrinking for release builds with clean keep rules for Room, DataStore, OkHttp, and Coil, and converted the 4 large login illustrations from JPG to WebP (`2.54 MB → 0.27 MB`).

### Removed
- **Minimal blank Companion canvas:** Replaced the heavy 6-tab Companion interface and background RA/PDF/video/notes polling with a clean blank canvas showing your matching theme, Animated Background (pure black on OLED), quiet top status strip (Wi-Fi, Bluetooth, battery, clock), and black sleep/dim curtain (tap to wake). Cross-Library Search indexing, Screen 2 controller keyboard, Home persistence, Bottom Screen During Games dim/sleep, and all existing Room database data remain intact.
- **12 redundant or dead Settings rows:** Removed `Layout Density`, `Default Home`, `Overlay Permission`, `Brightness Permission`, `Storage Access`, `RomM Sync`, `Create Custom Collection`, `Current Version`, `Auto-Check Updates`, `Include Pre-Releases`, duplicate `Haptics` toggle, and duplicate `Swap Displays` row (keeping underlying preference and backup fields compatible).
- **Unused UI & legacy vector code:** Deleted unused `ConsoleFolderCard`, `ContinuePlayingCard`, `CompanionVideoPreviewPlayer`, 14 legacy hand-drawn console vector routines in `ConsoleHardwareEmblem`, unused `KeepGridItemVisible`, and dead `QUICK_ITEM_*` constants.

## [v0.1.0-alpha.29] - 2026-12-26

### Added
- **Human-crafted console artwork, official vector logos & monochrome badges (all 52 systems):** Bundled studio hardware illustrations and crisp pure-white vector console logos on 3D Cover-Flow and folder cards (keeping custom URL overrides as top priority), plus tinted monochrome silhouette badges across Emulator Profiles, Downloads, RomM, and compact headers.
- **In-app Artwork & Open-Source Credits:** Added a controller-scrollable **Artwork & Credits** page in **Settings → System & Updates → Updates & About** (plus root `NOTICE.md`) crediting Szymon Kulak, ES-DE Linear (Northwestern Software AB, Leon Styhre & Weestuarty), Dan Patrick, and Libretro / RetroArch Assets.

### Improved
- **Xbox 360–inspired overlapping Left Blade menu:** Removed the top `LT`/`RT` tab bar in favor of curved split-edge overlapping blades with tappable peeking spines (`RT` / `LT`), a shared app logo and status header on both blades, larger bold Pages labels (`18sp → 21sp`), and single smooth slide haptics when gliding between blades.
- **Redesigned Quick Settings blade:** Moved **Brightness** and **Volume** sliders to the top (`A` on Volume toggles Mute) followed by a 2-column illuminated toggle and action grid (`Wi-Fi`, `Bluetooth`, `Mute`, `Auto-Bright`, `Haptics`, `Menu SFX`, `Swap Screens`, `Search`, `Apps Filter`, and `Android Settings`) with zero orphan half-rows.
- **Stronger 3D Cover-Flow console deck:** Cranked inward side-card tilt up to `±56°–65°` with closer `9f` perspective camera depth, crisp leading/inner bevel edge highlights, and full edge-to-edge horizontal spread (`±6` cards filling both wings).
- **1:1 touch swiping & momentum fling:** Continuous float-index drag tracks finger movement 1:1 with natural momentum decay on release, while D-pad/stick taps glide on a snappy `Spring.StiffnessMediumLow` (`0.85` damping) spring.
- **Solid opaque cards & hero contrast:** Kept every card 100% opaque (zero bleed-through) with a progressive black dimming scrim (`0%` center → `18%` → `36%` → up to `64%`), elevated hero center card (`1.22×` scale vs `0.76×` neighbors down to `0.60×`) with a bright white border/glow, and descending `-|distance|` overlap ordering.
- **3-line slow-fading console metadata:** Stacked **Console Name**, **Manufacturer • Year**, and **Game count** cleanly beneath the hero card with a debounced slow fade (`450ms` in / `350ms` out).

### Fixed
- **Dual-screen Home button Companion persistence:** Registered `CompanionActivity` as official `CATEGORY_SECONDARY_HOME`, prevented it from running on the primary display, tracked live resumed/stopped state in `DualScreenEngine`, and added a post-Home watchdog/reclaim guard so pressing Home keeps the Companion screen visible without losing your active Companion tab or Library spot.

## [v0.1.0-alpha.28] - 2026-12-26

### Added
- **3D fanned cover-flow console deck:** Replaced the flat Library landing grid with a 60fps portrait (`2:3`) 3D carousel — center card faces forward with a crisp glow and shadow, neighboring cards fan inward with subtle dimming and edge highlights, and only the focused console's name and `Year • Manufacturer • Games` line appear underneath.
- **RomM account login:** Sign in with **Username & Password** or an optional **Client API Token** using `LB`/`RB` (or tap) to switch tabs, sharing the Server URL between the RomM hub and **Settings → RomM Server & Login** (with automatic OAuth2 token fallback on HTTP 401 and passwords/tokens excluded from backups).
- **Animated backgrounds (10 styles):** Choose `Theme Default`, `Off`, `Silk Waves`, `Ambient Orbs`, `Starfield Bokeh`, `Aurora Curtains`, `Horizon Grid`, `Floating Geometry`, `Circuit Pulse`, or `Gentle Embers` — synced on both screens, visible over OLED Pitch Black, and paused under Reduce Motion.
- **Console button icon packs (5 options):** Added **AYN** *(default)*, **Nintendo**, **PlayStation** (vector `✕ ○ □ △`), **Xbox**, and **Dreamcast** glyphs that still respect **Swap A/B & X/Y**.
- **More UI navigation sound packs (8 + Mute):** Added **Switch Snap**, **XMB Crystal**, **Dream Chime**, **Arcade Chip**, and **Mechanical Switch**.
- **Vibration strength slider:** Added a `0%–100%` haptics intensity slider in Settings with an immediate preview tap as you adjust it.
- **Dual-Thumb keyboard mode:** Press **SELECT** on the built-in keyboard to toggle a remembered split two-cursor typing mode (`LT`/`A` left, `RT` right, `L3` Shift, `R3` Symbols, single `START` submit).

### Improved
- **Faster cover-flow scrolling & backdrop crossfades:** All card motion runs smoothly in `graphicsLayer`, renders only the center `±5` visible window, uses downsampled cached artwork, and debounces full-screen backdrop crossfades (`~120ms`).
- **Cleaner changelog & What's New page:** Organized release notes into categorized short bullet points (`Added`, `Improved`, `Fixed`, `Removed`) with proper bold and code formatting inside the app.
- **Integrated keyboard polish:** Removed the outer border, added 4-edge wraparound and visual-column memory, faster hold-repeat speed, hold-repeat on `X`/`LB`/`RB`, `Right Stick` cursor sliding, `L3`/`R3` home jumps (`F`/`J` or `4`/`6`), 3-tier key shading, a larger preview box with blinking thick caret and tap-to-place cursor, floating slide-to-aim touch key previews, layered mechanical haptics, and a spread-out legend that trims cleanly on compact screens so `START Done` never clips.
- **Simplified console & folder cards:** Streamlined shared deck cards into a single seamless rounded frame without footer bars, watermarks, or extra clutter.
- **Squared rounded buttons:** Replaced angled 45° chamfered corners with crisp slightly rounded (`4–8dp`) corners across menus, buttons, chips, and focus frames.

### Fixed
- **Built-in ambient background music:** Replaced the single deep drone with a 24-second seamless 4-chord menu loop (`Fmaj7 → G6 → Em7 → Am9`), soft sub-bass, plucked celesta arpeggios, smooth cosine crossfades, and a modulo-wrapped echo tail.
- **Keyboard repeat & touch tracking:** Disabled rapid `LT`/`RT` trigger repeat while the keyboard is open, fixed row-0 touch preview placement and coordinate tracking, and ensured `LB`/`RB` tab switching inside the RomM login modal never reads stale focus state.

## [v0.1.0-alpha.27] - 2026-12-26

### Added
- **Dedicated Number Pad:** Opens a full-screen numeric keypad for ID fields (like RetroAchievements Game ID), starting centered on **5**.
- **Smart starting focus:** Automatically highlights **Paste** when opening an empty API key, token, or password field.

### Improved
- **Full-height Companion keyboard:** Fills 100% of the second screen edge-to-edge with a slim preview bar, no horizontal scrolling on the top quick-bar, and `Start` always visible in the bottom legend.
- **Single-screen keyboard sizing:** Docks cleanly across the bottom **58%** of the screen so the form above stays visible.
- **Crisper key borders & larger bold text:** Sharper chamfered outlines, distinct keycap fills (including OLED Pitch Black), thicker accent focus border, and larger bold characters (`17–18sp`, `22sp` on the Number Pad).
- **Context-aware symbols & quick-bars:** Replaced bottom-row `◄`/`►` buttons (`LB`/`RB` moves the cursor) with the top 3 symbols for each field beside Spacebar, and tailored the top quick-bar per input type:
  - **Server / IP:** `.` `:` `/` beside Spacebar plus `http://`, `https://`, `192.168.`, `.com`, `.local`, `Paste`, `Clear`, `Revert`.
  - **Username:** `_` `-` `.` beside Spacebar plus `@`, `Paste`, `Clear`, `Revert`.
  - **Token / Key:** `-` `_` `.` beside Spacebar plus `Paste`, `!`, `@`, `#`, `Clear`, `Revert`.
  - **Notes:** `.` `,` `-` (plus `↵`) beside Spacebar plus `:`, `?`, `!`, `/`, `#`, `Paste`, `Clear`, `Revert`.
  - **General / Search / Titles:** `-` `:` `'` beside Spacebar plus `&`, `.`, `/`, `!`, `?`, `Paste`, `Clear`, `Revert`.

## [v0.1.0-alpha.26] - 2026-12-26

### Added
- **Built-in controller keyboard:** Pressing **A** on any text box opens a custom chamfered QWERTY keyboard instead of Android's keyboard (`A` types, `X` deletes, `Y` spaces, `LB`/`RB` moves cursor, `LT` cycles Shift/Caps, `RT` toggles symbols, `Start` jumps/submits, `B` keeps text and closes), with URL quick-keys, Paste, Clear, Revert, password eye toggle, sound/haptics, and USB/Bluetooth keyboard support.
- **Dual-screen keyboard routing:** Always opens full-screen on the second screen in dual-screen mode (auto-waking it if dimmed) and docks at the bottom in single-screen mode.
- **Unified Library folders:** Replaced the top shelves with paged etched folder cards in order: **All** → **Recent** (up to 15 games) → **Favourites** → Custom Collections → Console folders.
- **Library folder controls & badges:** Added console tags on game cards inside multi-console folders, **Y** for Surprise Me, and **X** to rename or delete custom collections.
- **Library Folders settings:** Added Settings toggles to show or hide **All**, **Recent**, and **Favourites**, plus a **New Custom Collection** button.
- **Dolphin switch heads-up tip:** Shows a brief tip if Dolphin holds onto its previous session when switching to a different game.

### Improved
- **Chamfered hardware plates:** Replaced rounded pill boxes across menus, controls, chips, badges, search fields, and dialogs with angled 45° chamfered plates (keeping box art cards, app icons, folder/modal frames, physical controller glyphs, thin underlines, and small dots intact).
- **Library landing header:** Added a top-left **Library** page title matching Settings.
- **Left Blade branding & tabs:** Replaced `"GUIDE"` at the top with the app logo and name (moving single-screen clock & battery beside Wi-Fi/Bluetooth) and replaced `LT`/`RT` pill tabs with bare text and a thin animated accent underline.
- **Borderless Quick Settings & center-glide rails:** Matched Quick Settings to the flat borderless Pages style, and tightened both the Left Blade Pages list and Settings categories rail so the hovered/focused item glides smoothly to center.

### Fixed
- **Standalone emulator game switching:** Added fresh-task launching and refined launch intents for Dolphin (fixing its launch screen), DuckStation, NetherSX2/ARMSX2, melonDS, Azahar/Citra, Switch emulators, Pizza Boy, and others so the 2nd launch opens the game instead of the emulator menu (RetroArch unchanged).
- **App updates on primary top screen:** Android app-update installers, "Install unknown apps" prompts, notification taps, and post-update relaunches now target the top primary screen on dual-screen devices.

### Removed
- **Library top clutter:** Removed the **Continue Playing** row and **Collections** pill bar from the top of Library.

## [v0.1.0-alpha.25] - 2026-12-26

### Improved
- **Condensed Left Blade Quick Settings:** Made rows, switches, and brightness/volume sliders thinner and tighter so the full list fits cleanly at a glance.

## [v0.1.0-alpha.24] - 2026-12-26

### Improved
- **Safer custom folder reset in Settings:** Pressing **Left** on a custom folder row no longer resets it by accident. Press **X** (or tap **X Reset**) to open a confirmation dialog defaulting to **Cancel**.

### Fixed
- **Alternating 2nd-attempt RetroArch launches:** Switching games while RetroArch 1.22 is open in the background now automatically cold-boots the new game on the same press instead of failing until the 3rd try.

### Removed
- **Background emulator closing & Shizuku:** Removed Shizuku, Enhanced Device Access, background emulator closing, the **Suspended Game** card, **PAUSED** badges, and **Close Running Game** so launching stays simple and standard on Android.

## [v0.1.0-alpha.23] - 2026-12-25

### Added
- **Home screen Suspend & Resume:** Pressing **Home** during a game placed it on a **Suspended Game** card with artwork, play time, **A Resume**, and **X Close** actions (pressing **Home** again resumed it; quitting cleared the card).
- **Paused badge & Close Running Game:** Added **PAUSED** badges on library tiles and **Close Running Game** at the top of Game Options (**X** still opened Game Options).

### Fixed
- **First-try emulator game switching:** Closed tracked background emulators before switching games while omitting `CLEAR_TASK` for RetroArch and following through automatically if RetroArch self-exited.

## [v0.1.0-alpha.17] - 2026-12-24

### Added
- **CI & automatic pre-release publishing:** Configured automatic `v0.1.0-alpha.N` pre-release publishing on every push to `main`.

### Improved
- **Borderless collapsible Settings rail:** Switched to a flush-left transparent rail (`30%` expanded → `10%` icon-only on `A`, `B` expands back) with a `2dp` divider, full-width tinted focus rows, enlarged pop-out titles, focus-only descriptions, and icon-led uppercase sub-category headers.
- **Reorganized 6-category Settings menu:** Grouped all 43 settings into **Appearance & Audio**, **Display & Controls**, **Library & Emulators**, **Cloud & Services**, **Backups & Saves**, and **System & Updates**.
- **Global vitals relocation:** Moved clock and battery out of primary headers into the **START Guide** (single-screen) and **Companion** screen (dual-screen) to reclaim screen space.
- **Borderless idle-fade controller prompts:** Replaced bottom pill bars with standalone theme-accented glyphs and one-word labels in fixed left/right order with configurable idle fade (`0.5s`, `0.8s`, `1s`, `Always On`, or `Off`).

### Fixed
- **CI debug signing fallback:** Fixed CI builds when `debug.keystore` is not present.

## [v0.1.0-alpha.16] - 2026-12-24

### Added
- **Collector typography & hardware controls:** Added **Space Grotesk** headings, **JetBrains Mono** numbers, segmented progress bars, mechanical sliders and switches, `◄ Value ►` steppers, pulsing loaders, **Reduce Motion**, **OLED Pitch Black**, floating prompts, and launch ignition audio/haptics.
- **8-Permission Guided Setup Checklist:** Split into **Essential** (*All Files Access*, *Default Home App*) and **Enhanced Experience** (*Bluetooth*, *Modify System Settings*, *Install Unknown Apps*, *Unrestricted Battery*, *Notifications*, *Display Over Other Apps*).
- **Ongoing transfer notifications:** Quiet progress notifications with **Pause** and **Cancel** buttons plus a single completion summary.

### Improved
- **Library Collector's Stage & drawers:** Added 4-slot **Continue Playing** shelf, **Collections** strip, paged `4×2` **Console Decks** with 14 etched silhouettes for all 52 systems, uncropped game cases, Spotlight Header, ~340ms Launch Ignition animation, disc picker/search overlays, and two-tab slide-in options drawers.
- **`3.92"` Companion Touch Desk:** Synced console accent lighting, 6-tab dock with availability dots, **Collector Card** with looping video previews (*Cover / Snap / Clip*), **Live Settings Help**, dark **Guide** reader (**Night Ink** PDF mode, `-5/+5` page jumps, `Mono`/`Prose`, font scale, inline **Find**), and upgraded **Trophies**, **Search**, **Notes**, and **Quick** tabs.
- **Settings & visual hubs:** Rebuilt **Settings** as two panes with an **Emulator Readiness** card, **RomM** as a `4×3` cover storefront, **RetroAchievements** as an artwork-matched **Trophy Room** with **Full Checklist**, **Downloads** with hero card and thumbnails, **Apps** (`5×3`) with Android TV banners, and live **Left Blade** badges.
- **Consistent dark console controls:** Replaced every remaining stock Android popup, text box, button, and checkbox.

## [v0.1.0-alpha.15] - 2026-12-24

### Added
- **Persistent RomM download queue:** System filters, multi-select batch downloads, sequential pause/resume/cancel/retry with partial-file resume, safe restart restoration, auto-linking into Library, and unified **App Update** + **Artwork Scrape** progress.
- **Offline RetroAchievements caching & MD5 matching:** Matches local ROMs (including single-ROM `.zip` files) by file fingerprint first and caches profiles, progress, checklists, and badge icons offline.
- **Top vs. Bottom Android app launching:** Choose default launch screen (**Top** or **Bottom**), launch one-off on either screen, or save a preferred screen per app.
- **Bottom-screen blackout during games:** Automatically blanks or dims the Companion screen during single-screen games (stays awake for DS, 3DS, Wii U, and Android apps; tap anywhere to wake).
- **Swap A/B & X/Y Buttons setting:** Switch globally between **AYN (A/B)** and **Xbox (B/A)** across controllers, virtual deck, and prompts.
- **ScreenScraper account & richer metadata:** Match games across 52 systems by fingerprint to pull descriptions, 5-star ratings, genres, developers, publishers, player counts, and artwork (passwords and dev keys are never exported in backups).
- **Status tags & Surprise Me:** Added **Playing / Backlog / Beaten** tags (single or bulk, filterable and searchable) and a **Y** random playable game picker preferring local ROMs.

### Removed
- **Legacy shortcuts & helpers:** Cleaned up old **Home** and **Streaming** shortcuts, placeholder cards, unused video snap helpers, and obsolete Home banner settings.

## [v0.1.0-alpha.14] - 2026-12-24

### Added
- **Gradual navigation acceleration & `# / A–Z` jump bar:** Holding D-pad/sticks accelerates smoothly, with a far-right alphabet bar (`LT`/`RT`) and transparent scrollbar for large lists.
- **Internal + SD Card combined library:** Optional **SD Card / Extra ROM Folder** merged with `/ConsoleFrontEnd/ROMs` (internal wins duplicates; offline SD games dim as **SD OFFLINE** while keeping stats), plus a **New Downloads Folder** toggle.
- **Automatic ES-DE media & `gamelist.xml` import:** Reads box art, fanart, logos, screenshots, videos, manuals, titles, descriptions, and release years without overwriting your edits.
- **52 ES-DE gaming systems:** Expanded from 20 to 52 systems including PS Vita, PS3, Game Gear, Sega CD, 32X, TurboGrafx-16/CD, Neo Geo, WonderSwan, Atari, classic computers, PICO-8, MS-DOS, ScummVM, and PC Ports.
- **Design guidelines:** Added `UI_GUIDELINES.md` capturing console and frontend UI research.

### Improved
- **Quiet automatic ROM scanning:** Runs automatically on startup and after storage permission is granted, and waits to create media folders until artwork is saved.
- **Expanded Android emulator presets:** Added installed-first cycling across all 52 systems, `.psvita` title-ID and PC shortcut support, and open-emulator fallback tips.

## [v0.1.0-alpha.13] - 2026-12-24

### Added
- **Shared `/ConsoleFrontEnd/` folder:** Centralizes games, artwork, music, backups, and updates with optional custom folder overrides and reset buttons in Settings.
- **ES-DE folder & media layout:** Standardized `ROMs/<system>/`, `downloaded_media/<system>/{covers,fanart,marquees,screenshots,videos,manuals,custom}` with `.nomedia`, `music/`, `backups/`, and `updates/`.
- **Roadmap documentation:** Added the Pass 5–8 roadmap to `ARCHITECTURE.md`.

### Improved
- **Launcher page lineup:** Reorganized hubs to **Library**, **Apps**, **RomM**, **RetroAchievements**, **Downloads**, and **Settings**.
- **Safer image cache clearing:** Protects videos, manuals, custom images, and `.nomedia`.

### Removed
- **Old Home & Streaming pages:** Replaced by the streamlined 6-hub layout.

## [v0.1.0-alpha.12] - 2026-12-23

### Added
- **Stylized top-left page titles:** Added to **Home**, **Apps**, **Streaming**, and **Settings** (keeping **Consoles** and **Games** headerless).

### Improved
- **Strict 5×3 paged Apps grid:** 15 full unclipped tiles per page navigable by D-pad/stick, vertical swipe, or page dots.
- **Headerless 4×3 paged Games grid:** 12 full unclipped cover cards per page with configurable footer height.
- **Cleaner first run:** Starts without layout-preview placeholder consoles or games.
- **Minimal Companion & Left Blade:** Removed outer border and top vitals bar on Companion and tightened Left Blade **Pages** spacing.

### Fixed
- **Double movement on triggers & sticks:** Deduplicated simultaneous `KeyEvent` and `MotionEvent` inputs from `LT`/`RT` and analog sticks while keeping D-pad taps instant.

## [v0.1.0-alpha.11] - 2026-12-23

### Fixed
- **In-app updater version detection:** Scans all returned GitHub releases (up to 30) and picks the highest newer version even if GitHub returns them out of order.

## [v0.1.0-alpha.10] - 2026-12-23

### Added
- **Immersive full-screen mode:** Enabled by default across both displays (edge swipe to peek), with Portrait cutout clearance and a toggle in Settings (backed up in JSON).
- **Unified Left Blade menu:** Opened with `START` or left-edge swipe (`40%` width, blurred backdrop on Android 12+), showing vitals at top, **Pages** centered by default, and **Quick Settings** on `LT`/`RT` (plus **Apps Filter** when on Apps).
- **Focus-following auto-scroll:** Keeps the active highlight visible across **Apps**, **Library**, **Home**, **Streaming**, **Settings**, **Emulator Profiles**, and **Left Blade**.

### Improved
- **Repurposed `LB`/`RB` shortcuts:** Switched to in-page tabs/filters while keeping `SELECT` for *Settings ↔ Home*.
- **Locked 5×3 Apps grid:** Headerless grid with icon, 1-line title, and pin icon only.
- **Companion label:** Renamed `"Guide"` to `"Menu"`.

## [v0.1.0-alpha.9] - 2026-12-23

### Added
- **Richer game media & scrape queue:** Clear logos (SteamGridDB), screenshots, Companion **Cover/Snap** toggle, and cancellable **Artwork Scrape Queue** (*Missing Only* / *Refresh All*).
- **Custom local media pickers:** Attach personal box art, hero banners, clear logos, or video snaps from **Options (`X`)** (protected from bulk refreshes and cache clears).
- **Hero Stage video snaps:** Muted looping video previews loaded automatically after a short pause.
- **5 theme packs & density presets:** *Obsidian Glass*, *XMB Silk Wave*, *Handheld Minimal*, *Retro CRT Glow*, and *OLED Pitch Black*, plus **Layout Density**, **Hero Stage** modes, and custom wallpaper.
- **UI sound packs & ambient BGM:** *Obsidian Tactile*, *Glass Chime*, *Retro Click*, *Mute*, independent SFX volume, and opt-in Ambient Background Music (off by default, auto-pauses on game launch).
- **Save Folder ZIP Snapshots:** Pack and safely restore registered emulator save folders (plus optional secret-free `launcher_backup.json`).

### Improved
- **Storage migration (`v2 → v3`):** Additive database upgrade preserving all existing data and backward compatibility with v1/v2 JSON backups.

## [v0.1.0-alpha.8] - 2026-12-23

### Added
- **Collections & smart lists:** *All Favorites*, *Recently Played*, *Never Played*, and custom playlists supporting ROMs and Android apps (pin, create, delete).
- **Cross-Library Search (`L3`):** Searches consoles, games, and apps via Screen 2 in dual-screen mode or an overlay in single-screen mode.
- **Sort, Filter, Batch Multi-Select & Multi-Disc:** `L2`/`R2` sort/filter, `R3` batch actions, and collapsed Disc 1/2/3 + `.m3u` sets with a disc picker.
- **Unified Game Options (`X`):** Launch, Choose Disc, Favorite (`Y`), emulator/core overrides, collections, artwork lookup, manual attachment, custom title, RA Game ID override, notes, and hide/unhide.
- **6-tab Screen 2 Companion desk:** *Desk*, *Trophies*, *Guide* (offline PDF/TXT/MD reader with page bookmarks), *Search*, *Notes*, and *Quick* with live In-Game banner.
- **Custom Emulator Builder:** Register any installed Android app and launch action without losing it on preset refreshes, plus Home pinning and play-time tracking for Android apps.

### Improved
- **Storage migration (`v1 → v2`) & Backup v2:** Seamless Room upgrade and v1-compatible JSON backups (API keys and tokens still excluded).

## [v0.1.0-alpha.7] - 2026-12-23

### Added
- **Console palette & cover plates:** Dual-tone colors, era labels, and fallback cover plates for all 20 built-in consoles, RomM systems, tabs, and streaming apps.
- **Soft UI navigation sounds:** Subtle focus ticks, confirm/back chimes, and swooshes that mute automatically when media volume is zero.

### Improved
- **Art-first console design:** Deep obsidian glass surfaces, tinted flowing wave backdrops, cleaner typography, lifted focus cards with corner ticks, sculpted button legends, and slide/fade transitions.
- **Refreshed screens:** Pinned Hero Stage spotlight on Home, cleaner Library/Apps/Streaming headers, grouped Settings sections, and tactile Companion desk with Play / Download & Play bar.
- **Dual-screen simulator frame:** Updated styling while keeping exact AYN Thor proportions.

## [v0.1.0-alpha.6] - 2026-12-23

### Added
- **RomM server integration:** Test/save server with a read-only API token, sync systems/descriptions/offline covers, mark cloud games with `CLOUD`, and run one-tap **Download & Play**.
- **RetroAchievements syncing:** Shows username, points, rank, latest unlock, and matching game progress on the Companion screen.
- **JSON backup export & restore:** Safely saves display settings, emulator picks, pinned apps, favorites, and play time (never exports API keys or tokens).
- **Completed Pass 2 integrations:** Finished 5/5 core services (`RomM`, `RetroAchievements`, `Artwork`, `Catalog`, and `Updater`).

## [v0.1.0-alpha.5] - 2026-12-23

### Added
- **20-system built-in catalog:** Release years, makers, descriptions, and common folder names.
- **Local ROM scanning:** Auto-cleans filenames, avoids duplicate disc tracks, and keeps favorites, artwork, and play time across rescans.
- **Emulator profiles & play-time tracking:** Install detection, per-console picker, direct launching, persistent favorites (`Y`), and automatic play-time tracking.
- **Automatic artwork caching:** Offline cover/title downloads (optional SteamGridDB key), on-demand lookup (`X`), cache size display, and clear-cache button.
- **In-app GitHub Releases updater:** "Include Pre-Releases" toggle (on by default), download progress, checksum checks, and install permission guidance.
- **"What's New" dialog:** Controller-friendly release notes shown once after updating and anytime from Settings.

## [v0.1.0-alpha.4] - 2026-12-23

### Improved
- **Larger virtual controller controls:** Expanded buttons, triggers, D-pad, face buttons, system buttons, and analog sticks to fill the controller deck cleanly.

## [v0.1.0-alpha.3] - 2026-12-23

### Added
- **AYN Thor virtual controller:** Stacked `L2`/`L1` and `R1`/`R2`, draggable cyan-ring sticks with `L3`/`R3`, cross D-pad, `X`/`Y`/`A`/`B` diamond, `SELECT`, `START`, `AYN`, `Home`, and `Back`.
- **Unified physical & virtual bindings:** Wired every button identically across all screens and the Quick Android Panel.

### Improved
- **Exact AYN Thor proportions:** Matched portrait simulator to the 6.0" `16:9` top screen and 3.92" `31:27` bottom screen (56.5% physical width ratio).
- **Crisp D-pad arrows:** Replaced deprecated arrow icons with drawn directional triangles.

## [v0.1.0-alpha.2] - 2026-12-23

### Fixed
- **Immediate startup crash:** Resolved launch crash on Samsung and other Android devices.
- **Startup safety checks:** Added defensive guards around brightness, volume monitoring, orientation changes, and secondary display detection.

## [v0.1.0-alpha.1] - 2026-12-23

### Added
- **Project foundation & architecture:** Native Android Kotlin/Jetpack Compose setup (`com.kvn92.androidfrontend`), Room tables, saved settings, and `ARCHITECTURE.md`.
- **Home launcher setup:** Selectable Android Home launcher with permissions for app discovery, secondary display, brightness, and updates.
- **Dual-screen & single-screen engine:** Auto-detection, manual mode switch, display swap, and automatic second-screen recovery on Home.
- **Portrait dual-screen simulator:** Top main screen, middle Companion screen, and bottom testing-only virtual controller.
- **Unified controller navigation:** D-pad/stick, `A`/`B`, `LB`/`RB`, `Start`, `Home`, optional haptics, and safe Back behavior.
- **Quick Android Panel:** Live battery, clock, Wi-Fi, Bluetooth, volume, brightness, and System Settings shortcut.
- **Apps, Streaming & ROM picker:** Installed app/game launching, streaming app detection, and saved ROM folder picker.
- **Reusable cards & Pass 2 interfaces:** Console folder cards, game box-art cards, and empty placeholders for RomM, RetroAchievements, artwork, console info, and self-updating.
