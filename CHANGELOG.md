# Changelog

## [Unreleased]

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
