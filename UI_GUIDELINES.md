# UI Design Guidelines — Console Front-End

Read this guide before designing or changing any screen. Every visual, layout, sound, and animation choice must make the device feel like **dedicated dual-screen gaming hardware**, never an Android phone app with controller support bolted on.

---

## 1. Our Core Identity: *"The Collector's Stage & Personal Touch Desk"*

Console Front-End combines the dramatic presentation of a living-room console with the speed, warmth, and organization needed for **thousands of games** across two screens:

- **Top Screen — The Collector's Stage (`6.0" 16:9` `120Hz`):** Pure game artwork, zero clutter, and instant controller muscle memory. Games and apps live in **fixed, zero-cutoff paged grids** (`4×3` for Games, `5×3` for Apps) inside clean **Console Decks** and **Collections**, floating over a living dark backdrop lit by the highlighted game's colors and key art.
- **Bottom Screen — The Personal Touch Desk (`3.92" 31:27` `60Hz`):** A calm, thumb-friendly companion display that breathes in the exact same color palette as the top screen while browsing, and shifts into a helpful low-glare **In-Game Companion** while playing. It holds everything that would crowd the top screen: Clear Logo, uncropped cover/screenshots, play time, emulator badge, one-tap **Play / Download**, RetroAchievements progress, game guides, personal notes, and touch search.
- **Single-Screen Mode:** When running on a single screen (or turning the bottom screen off to save battery), the top screen stays just as clean while the **Left Blade (`START`)**, **Game Options Sheet (`X`)**, and **Global Search (`L3`)** slide in smoothly on demand.

---

## 2. Expanded Reference Matrix — What We Borrow & What We Avoid

| Reference System / Frontend | Best Strength We Borrow | Mistake We Leave Behind |
| :--- | :--- | :--- |
| **PS3 & PSP (XMB)** | Whisper-fast 2-axis muscle memory, soft flowing silk wave, full-screen game art fade-in on hover, and a single universal Options button. | Long unpaged vertical lists that bog down once you pass a few hundred games. |
| **PS Vita (LiveArea)** | Treating every game launch like a special event, gentle anti-burn-in idle motion, warm ambient music, and an unmistakable **Play** gate. | Touch-only menus, round bubbles that crop box art, and missing folders. |
| **PS4 & PS5** | Full-screen atmospheric art takeover, **Welcome Hub** personal vitals, **Trophy mastery cards**, smooth music crossfades, and 1:1 physical controller vibration ticks. | Burying big libraries behind a short recent row or changing familiar button habits. |
| **Xbox 360 (Blades & NXE)** | Instant color-coded orientation, crisp directional blade swooshes, upright box-art presence, and a **Guide Blade (`START`)** that opens anywhere without losing your spot. | Later flat ad-style tiles and uneven promo boxes that break D-pad movement. |
| **Xbox Series X\|S** | Leaving generous open breathing room for dynamic background art, fast Guide tab switching, and a clean console **Download Queue**. | Busy store rows that bury your owned games under promotions. |
| **GameCube, OG Xbox & Wii** | Distinct hardware personality, mechanical/crystalline sound character, and cozy welcoming idle room-tone that makes just sitting on the menu enjoyable. | Slow multi-screen depth dives just to reach basic settings. |
| **Nintendo DSi, 3DS & Wii U** | True **dual-screen choreography**: clean visual stage on top (no finger smudges) + tactile personal desk on bottom, plus short per-game hover charm. | Wii U's notorious multi-second delays opening settings and menus. |
| **Nintendo Switch & Switch 2** | Instant wake-and-play speed, glowing focus border drawn *outside* the artwork, subtle pitch-varied wooden/glassy clicks, and razor-short HD vibration snaps. | One endless flat row for 1,000+ games, zero themes/music, and menu sounds with no separate volume slider. |
| **SteamOS / Big Picture** | High-contrast dark readability, **always-visible bottom controller button prompts**, rich sort/filter pills, and split-pane controller settings. | Overcrowded PC-store tabs and tiny desktop-sized text on a small handheld screen. |
| **Analogue OS** | Museum-grade restraint, ultra-sharp readable type, aligned numbers for years and play hours, and treating retro consoles like cherished hardware history. | Stark text-only lists with no box art or visual collections. |
| **OnionOS & MinUI / NextUI** | **Instant pick-up-and-play speed** ("Game Switcher" / quick resume of your last few games) and total elimination of underlying OS popups or distractions. | Minimalism so bare that browsing a colorful visual collection loses its sense of ceremony. |
| **ES-DE (*Art Book Next / Canvas / Iconic*)** | Universal `ROMs/` + `downloaded_media/` folder standard, *coffee-table art book* restraint, Clear Logos, delayed muted video previews, and scaling up to 10,000+ ROMs. | Single-screen-only design, deep nested menus, and needing separate helper apps for Android games. |
| **Beacon Game Launcher** | Clean, breathing, uncropped box-art grids that cure choice paralysis and treat native Android games as first-class equals beside retro systems. | Single-screen focus and lighter built-in cloud/achievement tools. |
| **Daijishō** | Curated per-console hardware decks, strong per-system Android emulator launching, and quick shoulder-button paging. | "Show everything at once" developer clutter — walls of tiny pills, cramped text, and awkwardly cropped covers. |
| **Cocoon (`3.0+`)** | Native **AYN Thor dual-screen pairing**, discrete **Page Mode** grids with zero cut-off rows, live second-screen *Game Info / Achievements* views, and frosted glass rims. | Heavy live blur on every card (causes stutter), filling Screen 2 with busywork, or hiding Android System Settings. |
| **NeoStation (`1.0`)** | Built-in **RomM** cloud browsing, **RetroAchievements** checklists, automatic **multi-disc grouping** (1 card instead of Disc 1/2/3 spam), and clear Installed vs. Missing emulator pickers. | Single-screen-first layout where the second display feels added on later. |
| **iiSU** | Unapologetic console soul (3DS / Wii U / PSP charm), curated platform icons, always-visible button legends, and 1-button screen swapping. | Multi-second lag when opening large system folders or switching tabs. |
| **Argosy (RomM Launcher)** | `L3` Quick Discovery menu (**Search, Random "Surprise Me", Recent, Top Unplayed**), controller `A`-to-edit value rows instead of phone forms, custom display font, and dimmed backdrop art that keeps text crisp. | Single-screen-first roots where dual-screen edge cases still feel secondary. |
| **Járngreipr (`Jarn 4.0`) & Mjolnir** | Clear **Stage (top)** + **Deck (bottom)** naming, Continue Playing shelf, bottom-screen *Now* poster + Random button, live wallpapers that auto-pause in games/Battery Saver, and rock-solid Home-button dual-screen restore. | Letting too many optional widget modes blur the boundary between console OS and phone launcher. |
| **WalkThor (`2.0`)** | **Physical launch ignition** (cartridge/disc spin-up feel as menu music fades out), automatic **OLED black/auto-dim bottom screen** during single-screen games, and 2-page/80-column formatted game guides. | Dense bubble clouds that get hard to scan cleanly once libraries reach thousands of titles. |
| **Boxshelf & Jump** | Physical-media nostalgia — respecting real **box, spine, cartridge, and disc proportions** with soft shelf shadows so digital files feel like real games you own. | Pure visual novelty if fast letter-jumping and search aren't right at your fingertips. |
| **Playnite (Fullscreen Themes)** | 1-button **Random Game ("Surprise Me")** roll that opens straight to game details, global anywhere-search, and sorting by real recent play activity. | Desktop setup complexity that should stay invisible during couch/handheld play. |

---

## 3. The 12 Rules That Make It Feel Like a Console (Not an Android App)

### 1. Ban Stock Phone Popups, Spinners & Touch Forms
- **Never use** centered white/grey phone popups, outlined mobile text boxes, thin phone progress lines, standard phone toggle switches, touch-only clouds of tiny chips, Android circular loading spinners, or labels that say *"Tap to..."*.
- **Use instead:** Slide-in **Console Action Sheets** navigated 100% by D-pad `Up/Down` with full-width rows, **`◄ Value ►` Controller Steppers** changed with `Left/Right` or `A`, sculpted mechanical pill switches, segmented/glowing progress bars, custom pulsing console emblems, and prompts that say **`Press A`**.

### 2. Respect Real Box-Art Shapes (Never Chop Cover Art)
- Retro game boxes came in **wide** (SNES, N64), **square** (PS1, Game Boy, DS), and **tall** (PS2, GameCube, Switch, Genesis, PSP) shapes. Cropping them all into one identical rectangle chops off logos and looks like a phone photo gallery.
- **Fit every cover intact** inside a clean dark matte showcase frame (with a subtle case rim highlight and soft drop shadow), or adapt the shelf proportion per console deck so artwork is **100% uncropped**.
- When cover art is missing, render a **stylized physical cartridge or disc case** in that system's colors with the full readable game title — never two-letter initials like a phone contact icon.

### 3. Keep Unfocused Grid Cards Pure (Kill the "Mini-Spreadsheet" Grid)
- Putting a thick text footer, year, system code, play-time tag, and multiple badges on all 12 cards at once creates 50+ competing scraps of text on one screen.
- **Let cover art fill the card.** Keep unfocused cards nearly pure artwork (at most a tiny discreet corner star, cloud icon, or multi-disc badge). Reveal the bold title, year, play time, and Clear Logo **on the focused spotlight banner and on the bottom Companion screen**.

### 4. Use True Console Display & HUD Typography
- Default Android phone fonts subconsciously remind players of email and phone settings.
- Pair a **bold, distinctive geometric display font** for console headers, game titles, and blade menus with a **crisp aligned HUD number font** strictly for years (`1994`), play time (`14h 22m`), trophy counts (`24/40`), and page counters (`03 / 18`) so numbers never jitter while scrolling.

### 5. Show a Persistent Console Button Legend Bar
- Phone apps force you to hunt for clickable header buttons (`Sync`, `+ Custom`, `Remove`). Real consoles never leave you guessing what your buttons do.
- Anchor a slim, translucent **Controller Legend Strip** at the bottom edge of every screen showing the active shortcuts with sculpted button caps (for example: `(A) Play  (X) Options  (Y) Favorite  (LB/RB) Sort  (LT/RT) A–Z  (START) Guide`), and make sure **every action on screen is reachable without touching the glass**.

### 6. Build a Split-Pane Console System Menu (Not a Phone Settings List)
- Replace long single-column phone settings lists with a **Two-Pane Console System Menu**:
  - **Left Rail:** Clean categories (*Display, Library & Storage, Emulators, Cloud & Trophies, Theme & Sound, System & Updates*).
  - **Right Pane:** Crisp D-pad rows with `◄ Value ►` steppers and mechanical switches, while the bottom Companion screen (or a side preview panel) explains what the highlighted setting does in plain English.

### 7. Give Game Launches & Folder Dives Physical Ceremony ("Ignition")
- Launching a game should never feel like switching to an Android calculator app.
- **Game Launch Ignition (`~300–400ms`):** When pressing `A` to play, briefly surge/zoom the game's artwork and Clear Logo forward, smoothly fade out menu background music, fire a warm harmonic launch chord + firm ignition vibration snap, and dim Screen 2 into its calm In-Game Companion state.
- **Spatial Zoom Depth:** Entering a Console Deck should feel like stepping *forward* into that console's room; pressing `B` steps *back out* onto the main shelf with your exact focus spot preserved.

### 8. Choreograph Both Screens Like One Piece of Hardware
- **Shared Lighting:** Both screens share the active console/game accent lighting so the hinge disappears visually.
- **Smart In-Game OLED Rest:** During single-screen gameplay on the top display, allow the bottom screen to **auto-dim or rest in true OLED black** (waking instantly on tap or button press for Guides, Trophies, or Notes) so it never glares in a dark room, burns in static bars, or drains battery.
- **Calm 60Hz Motion Below:** Keep fast grid paging on the `120Hz` top display and use gentle crossfades (never heavy per-card live blur or scrolling tickers) on the `60Hz` bottom display so dual-refresh hardware stays buttery smooth.

### 9. Cure 5,000-Game "Choice Paralysis" With Pick-Up-and-Play Rituals
- **Continue Playing / Quick Switcher:** Surface your last few played games prominently so jumping back in takes **1 second** from wake.
- **"Surprise Me" Random Game Roll:** Provide a 1-button random pick (across all games or inside the current console/collection) with a playful shuffle tick that lands on a game ready to play.

### 10. Style Cloud, Trophies, Downloads & Apps Like First-Party Console Hubs
- **RomM Cloud Vault:** Present cloud games like a console digital storefront (artwork tiles, clear `CLOUD` vs. `INSTALLED` status, 1-press download-and-play) rather than a server table.
- **RetroAchievements Trophy Room:** Present achievements like **PS5 Trophies / Xbox Achievements** — bold Player Mastery card, game art banners with segmented progress bars, and gleaming unlocked vs. locked medallions.
- **Downloads Queue:** Present active and queued ROM, artwork, and update transfers like the **Xbox / SteamOS Transfer Queue** with hero game art and glowing segmented progress.
- **Apps Hub:** Frame uneven round/square Android app icons inside unified console tile plates (using wide TV banner art whenever an app includes it) so Android utilities never look out of place.

### 11. Mask Android Completely (Zero "OS Mask-Slips")
- **Never show raw technical paths or package names** — display friendly names (`Default (/ConsoleFrontEnd/ROMs)`, `RetroArch • mGBA`) instead of raw Android storage URIs or Java package IDs.
- **Keep phone keyboards off the Top Stage:** On dual-screen devices, always open text entry (Search, Notes, Collection naming, API keys) on the **bottom touch desk**; on single-screen devices, keep text popups controller-friendly and cleanly dismissible with `B`.
- **Never leak stock Android accidentally:** Keep edge-to-edge immersive mode on, prevent `B` at the root screen from minimizing or blinking the launcher, and keep Wi-Fi, Bluetooth, Brightness, Volume, Battery, and a clean 1-tap exit to Android System Settings tucked inside the `START` Left Blade.

### 12. Sync Sight, Warm Audio & Crisp Haptics in Under 16ms
- **Visual + Sound + Vibration Lockstep:** Every D-pad move fires an instant outer focus glow, a warm woody/glassy click (`±3%` natural pitch variation so holding a direction sounds musical, never robotic), and a razor-short mechanical vibration detent — throttled cleanly during fast hold-scroll so it never drones.
- **Cozy Optional Ambience:** Support soft background menu music (and optional short hover themes) with its own independent volume slider, automatic fade-out on game launch, and instant pause when the screen sleeps.

---

## 4. Large-Library Scaling Rules (10 to 10,000+ Games)

1. **Hierarchy:** Continue / Collections & Console Hardware Decks → Paged `4×3` Games / `5×3` Apps Grids (with multi-disc games grouped into **1 single card**) → Flat 1-Button Options Sheet (`X`).
2. **The 3 Speed Gears:**
   - **Gear 1 (Precision):** Single D-pad / stick tap moves 1 crisp slot with zero lag.
   - **Gear 2 (Glide):** Holding D-pad or analog stick ramps up smoothly through 3 stages (and automatically skips page-slide animations at high speed so cards never blur behind your cursor).
   - **Gear 3 (Warp):** `LT` / `RT` jumps letters along the far-right `# / A–Z` bar (with its transparent position scrollbar), while `L3` opens instant cross-library search.
3. **Zero-Stutter Media Loading:** Wait for a short hover pause (`~400–600ms`) after focus settles before loading heavy high-res fanart backdrops or muted gameplay video previews so rapid scrolling stays locked at full frame rate.

---

## 5. Quick Pre-Flight Checklist (Check Before Any `ui/` Change)

### Always Do
- [ ] Draw focus glows, borders, and subtle scale lift *outside* artwork bounds — zero cut-off edges on any row or column.
- [ ] Keep every screen, popup, and setting 100% operable with a controller alone (zero touch-only buttons) while keeping bottom-screen touch targets generous and comfortable.
- [ ] Keep top-level navigation to **2 presses to play** from wake, and unwind every sheet/bar/folder predictably with `B`.
- [ ] Respect **Reduce Motion** and **OLED Pitch-Black** modes everywhere.

### Never Do
- [ ] **NO** endless single-row carousels for full libraries.
- [ ] **NO** cut-off cards, half-visible rows, or cropped box-art logos.
- [ ] **NO** Material Design ripples, stock Android popups, circular phone spinners, floating `+` buttons, or walls of tiny metadata pills.
- [ ] **NO** tiny unreadable text on the `3.92"` bottom screen — fewer words at a larger size always wins.
- [ ] **NO** live multi-card blur during scrolling (reserve background blur strictly for full-screen overlays like the `START` Left Blade).

---

## 6. Locked-In Hardware Identity: *Tactile Physical Collector Shelf*

- **Collector Typography:** Pair **Space Grotesk** (Regular / Medium / Bold) for console headings, game titles, and menus with **JetBrains Mono** (Medium / SemiBold / Bold) using aligned tabular numerals for years, play time, trophy progress, page numbers, clock, and battery percentage.
- **Precision Collector Focus Frame:** Draw a crisp `2dp` console-tinted outer border, soft outer halo, subtle upper corner glint, and gentle `1.035×` lift outside artwork bounds so zero pixels of cover art are clipped.
- **Machined Hardware LED Controls:** Replace all stock Android spinners, linear progress bars, sliders, toggles, and ripples with shared sculpted components (`ConsoleSegmentedBar`, `ConsoleMechanicalSlider`, `ConsoleMechanicalSwitch`, `ConsoleValueStepper`, `ConsolePulsingLoader`, and ripple-free `consoleClickable`).
- **Floating Prompts & Whisper Vitals:** Anchor floating, console-tinted button prompts along the bottom edge (toggleable in Settings) and keep a whisper-quiet clock + battery readout in the top-right corner.
- **Physical Cases & Slide-In Drawers (UI Pass 2+):** Unfocused `4×3` game cards stay pure artwork with at most 4 subtle corner pips (Favorite star, Multi-disc stack, Cloud/Offline indicator, RetroAchievements pip). Per-game and per-app actions open in right-hand two-tab (`LB`/`RB`: Quick / Details) slide-in drawers.
- **8-Permission Guided Setup Checklist:** On first run or upgrade until completed, present a controller-navigable dark console checklist split into **Essential** (`All Files Access`, `Default Home App`) and **Enhanced Experience** (`Nearby Devices / Bluetooth`, `Modify System Settings`, `Install Unknown Apps`, `Unrestricted Battery`, `Notifications`, `Display Over Other Apps`) with live readiness counts and quiet foreground transfer notifications (`Pause`/`Cancel` buttons + one completion summary).
- **Reduce Motion & OLED Pitch-Black:** Respect `LocalReduceMotion` (instant transitions and calm static loaders/focus frames) and `OLED_PITCH_BLACK` (true `#000000` background and modal surfaces) across every screen and overlay.

---

Before modifying any screen, component, theme, sound, or animation inside `ui/`, check `UI_GUIDELINES.md` and `ARCHITECTURE.md`.
