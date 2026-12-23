package com.kvn92.androidfrontend.core.di

import com.kvn92.androidfrontend.data.model.ConsoleInfo
import com.kvn92.androidfrontend.data.model.GameItem

/**
 * Toggleable Pass 1 UI layout-preview slots so Home, Library, and the Companion screen
 * can be tested with realistic cards immediately while keeping data/remote/ pure interfaces.
 * Disabled cleanly via Settings ("Show Layout Preview Placeholders").
 */
object Pass1PreviewCatalog {
    val previewConsoles: List<ConsoleInfo> = listOf(
        ConsoleInfo(
            id = "preview_snes",
            name = "Super Console 16-Bit",
            shortName = "SNES",
            releaseYear = 1990,
            manufacturer = "Preview Hardware Slot",
            bio = "Reusable Pass 1 console folder slot. In Pass 2, ConsoleCatalog populates real release years, manufacturers, hardware bios, photos, and logos.",
            gameCount = 3,
            isPreviewPlaceholder = true
        ),
        ConsoleInfo(
            id = "preview_gba",
            name = "Pocket Handheld 32",
            shortName = "GBA",
            releaseYear = 2001,
            manufacturer = "Preview Hardware Slot",
            bio = "Reusable handheld folder slot ready for scraped artwork, emulator launch profiles, and SAF ROM scanning in Pass 2.",
            gameCount = 2,
            isPreviewPlaceholder = true
        ),
        ConsoleInfo(
            id = "preview_ps1",
            name = "Disc Station Classic",
            shortName = "PS1",
            releaseYear = 1994,
            manufacturer = "Preview Hardware Slot",
            bio = "Reusable disc-era folder slot showing how Companion desk displays focused platform metadata while Screen 1 browses.",
            gameCount = 2,
            isPreviewPlaceholder = true
        )
    )

    val previewGames: List<GameItem> = listOf(
        GameItem(
            id = "preview_game_1",
            consoleId = "preview_snes",
            title = "Box Art Slot Alpha",
            description = "Sample layout card for testing focus glow, Continue Playing shelf, and Screen 2 live details.",
            releaseYear = 1994,
            playTimeMinutes = 145,
            isFavorite = true,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_2",
            consoleId = "preview_snes",
            title = "Box Art Slot Beta",
            description = "Toggle preview cards off in Settings once real RomM or SAF ROM libraries are connected in Pass 2.",
            releaseYear = 1995,
            playTimeMinutes = 42,
            isFavorite = false,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_3",
            consoleId = "preview_snes",
            title = "Box Art Slot Gamma",
            description = "Tap Confirm/A to test favorite toggle inside Pass 1 layout preview mode.",
            releaseYear = 1996,
            playTimeMinutes = 0,
            isFavorite = false,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_4",
            consoleId = "preview_gba",
            title = "Handheld Card One",
            description = "Placeholder box art slot ready for Pass 2 ArtworkScraper offline caching.",
            releaseYear = 2002,
            playTimeMinutes = 80,
            isFavorite = true,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_5",
            consoleId = "preview_gba",
            title = "Handheld Card Two",
            description = "Placeholder card demonstrating subfolder D-pad navigation and Back unwinding.",
            releaseYear = 2004,
            playTimeMinutes = 18,
            isFavorite = false,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_6",
            consoleId = "preview_ps1",
            title = "Disc Title Slot I",
            description = "Placeholder card wired to the same immutable GameItem contract used by Room.",
            releaseYear = 1997,
            playTimeMinutes = 210,
            isFavorite = true,
            isPreviewPlaceholder = true
        ),
        GameItem(
            id = "preview_game_7",
            consoleId = "preview_ps1",
            title = "Disc Title Slot II",
            description = "Press Back/B to return cleanly from this console subfolder to the Library grid.",
            releaseYear = 1999,
            playTimeMinutes = 0,
            isFavorite = false,
            isPreviewPlaceholder = true
        )
    )
}
